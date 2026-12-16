package ferritealloy.impl;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;
import org.spongepowered.asm.mixin.transformer.ext.IExtension;
import org.spongepowered.asm.mixin.transformer.ext.IExtensionRegistry;
import org.spongepowered.asm.mixin.transformer.ext.ITargetClassContext;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.concurrent.atomic.LongAdder;

public final class MixinSourceRelease implements IExtension {
    private static final Logger LOGGER = LoggerFactory.getLogger("ferritealloy");
    private static final LongAdder RELEASED = new LongAdder();
    private static final LongAdder VERIFIED = new LongAdder();
    private static final LongAdder MISMATCHES = new LongAdder();
    public static final String VERIFY_PROPERTY = "ferritealloy.mixinSources.verify";

    private final Field mixins;
    private final Field state;
    private final Field classNode;
    private final MixinTargetTracker<IMixinInfo> tracker = new MixinTargetTracker<>();
    private volatile boolean disabled;

    private MixinSourceRelease(Field mixins, Field state, Field classNode) {
        this.mixins = mixins;
        this.state = state;
        this.classNode = classNode;
    }

    public static void register() {
        try {
            Object transformer = MixinEnvironment.getCurrentEnvironment().getActiveTransformer();
            if (!(transformer instanceof IMixinTransformer mixinTransformer)) {
                LOGGER.warn("FerriteAlloy: no active Mixin transformer, releaseMixinSources does nothing");
                return;
            }
            IExtensionRegistry registry = mixinTransformer.getExtensions();
            Method add = registry.getClass().getMethod("add", IExtension.class);
            Class<?> contextClass = Class.forName("org.spongepowered.asm.mixin.transformer.TargetClassContext");
            Field mixins = contextClass.getDeclaredField("mixins");
            mixins.setAccessible(true);
            Class<?> mixinInfoClass = Class.forName("org.spongepowered.asm.mixin.transformer.MixinInfo");
            Field state = mixinInfoClass.getDeclaredField("state");
            state.setAccessible(true);
            Field classNode = state.getType().getDeclaredField("classNode");
            classNode.setAccessible(true);
            if (classNode.getType() != ClassNode.class) {
                throw new NoSuchFieldException("MixinInfo.State.classNode is a " + classNode.getType());
            }
            MixinEnvironment.Option.valueOf("CLASSREADER_EXPAND_FRAMES");
            add.invoke(registry, new MixinSourceRelease(mixins, state, classNode));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LOGGER.warn("FerriteAlloy: could not register releaseMixinSources with this Mixin version, it does nothing", e);
        }
    }

    @Override
    public boolean checkActive(MixinEnvironment environment) {
        return !disabled;
    }

    @Override
    public void preApply(ITargetClassContext context) {
    }

    @Override
    public void postApply(ITargetClassContext context) {
        if (disabled) {
            return;
        }
        try {
            String target = context.getClassInfo().getClassName();
            for (Object mixin : (Collection<?>) mixins.get(context)) {
                IMixinInfo info = (IMixinInfo) mixin;
                if (tracker.transformed(info, info.getTargetClasses(), target)) {
                    release(mixin, info);
                }
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            disabled = true;
            LOGGER.warn("FerriteAlloy: releaseMixinSources failed and switched itself off", e);
        }
    }

    private void release(Object mixin, IMixinInfo info) throws ReflectiveOperationException {
        Object mixinState = state.get(mixin);
        if (mixinState == null || !(classNode.get(mixinState) instanceof ClassNode source)
                || source instanceof ReleasedSourceTree) {
            return;
        }
        String className = info.getClassName();
        int flags = MixinEnvironment.getCurrentEnvironment()
                .getOption(MixinEnvironment.Option.valueOf("CLASSREADER_EXPAND_FRAMES")) ? ClassReader.EXPAND_FRAMES : 0;
        ReleasedSourceTree released;
        try {
            released = new ReleasedSourceTree(source, flags);
        } catch (RuntimeException e) {
            LOGGER.debug("FerriteAlloy: keeping the tree of mixin {} (ASM cannot write it)", className, e);
            return;
        }
        if (Boolean.getBoolean(VERIFY_PROPERTY)) {
            verify(source, released, className);
        }
        classNode.set(mixinState, released);
        RELEASED.increment();
    }

    private static byte[] write(ClassNode node) {
        org.objectweb.asm.ClassWriter writer = new org.objectweb.asm.ClassWriter(0);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static String text(ClassNode node) throws ReflectiveOperationException {
        java.io.StringWriter out = new java.io.StringWriter();
        node.accept((org.objectweb.asm.ClassVisitor) Class.forName("org.objectweb.asm.util.TraceClassVisitor")
                .getConstructor(java.io.PrintWriter.class).newInstance(new java.io.PrintWriter(out)));
        return out.toString();
    }

    private static String firstDifference(ClassNode original, ClassNode reread) {
        try {
            String[] a = text(original).split("\n");
            String[] b = text(reread).split("\n");
            for (int i = 0; i < Math.min(a.length, b.length); i++) {
                if (!a[i].equals(b[i])) {
                    return "\n  line " + i + " original: " + a[i].trim() + "\n  line " + i + " reread:   " + b[i].trim()
                            + "\n  (" + a.length + " vs " + b.length + " lines)";
                }
            }
            return "\n  text equal up to the shorter one (" + a.length + " vs " + b.length + " lines)";
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return " (no text diff: " + e + ")";
        }
    }

    private static void verify(ClassNode source, ReleasedSourceTree released, String className) {
        VERIFIED.increment();
        try {
            if (!java.util.Arrays.equals(write(source), write(released))) {
                MISMATCHES.increment();
                LOGGER.error("FerriteAlloy: mixin {} read again differs from the tree Mixin loaded first{}", className,
                        MISMATCHES.sum() <= 6 ? firstDifference(source, released) : "");
            }
        } catch (RuntimeException e) {
            MISMATCHES.increment();
            LOGGER.error("FerriteAlloy: could not verify mixin {} read again", className, e);
        }
    }

    @Override
    public void export(MixinEnvironment env, String name, boolean force, ClassNode classNode) {
    }

    public static long released() {
        return RELEASED.sum();
    }

    public static long verified() {
        return VERIFIED.sum();
    }

    public static long verifyMismatches() {
        return MISMATCHES.sum();
    }
}
