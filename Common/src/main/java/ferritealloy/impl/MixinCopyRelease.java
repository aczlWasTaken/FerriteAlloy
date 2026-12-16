package ferritealloy.impl;

import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;
import org.spongepowered.asm.mixin.transformer.ext.IExtension;
import org.spongepowered.asm.mixin.transformer.ext.IExtensionRegistry;
import org.spongepowered.asm.mixin.transformer.ext.ITargetClassContext;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.concurrent.atomic.LongAdder;

public final class MixinCopyRelease implements IExtension {
    private static final Logger LOGGER = LoggerFactory.getLogger("ferritealloy");
    private static final LongAdder MIXINS = new LongAdder();
    private static final LongAdder LABELS = new LongAdder();

    private final Field mixins;
    private final Field state;
    private final Field classNode;
    private volatile boolean disabled;

    private MixinCopyRelease(Field mixins, Field state, Field classNode) {
        this.mixins = mixins;
        this.state = state;
        this.classNode = classNode;
    }

    public static void register() {
        try {
            Object transformer = MixinEnvironment.getCurrentEnvironment().getActiveTransformer();
            if (!(transformer instanceof IMixinTransformer mixinTransformer)) {
                LOGGER.warn("FerriteAlloy: no active Mixin transformer, releaseMixinCopies does nothing");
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
            add.invoke(registry, new MixinCopyRelease(mixins, state, classNode));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LOGGER.warn("FerriteAlloy: could not register releaseMixinCopies with this Mixin version, it does nothing", e);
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
            for (Object mixin : (Collection<?>) mixins.get(context)) {
                Object mixinState = state.get(mixin);
                if (mixinState != null && classNode.get(mixinState) instanceof ClassNode source) {
                    LABELS.add(SourceTreeLabels.reset(source));
                    MIXINS.increment();
                }
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            disabled = true;
            LOGGER.warn("FerriteAlloy: releaseMixinCopies failed and switched itself off", e);
        }
    }

    @Override
    public void export(MixinEnvironment env, String name, boolean force, ClassNode classNode) {
    }

    public static long mixinsProcessed() {
        return MIXINS.sum();
    }

    public static long labelsReset() {
        return LABELS.sum();
    }
}
