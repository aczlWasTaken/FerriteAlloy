package ferritealloy.mixin.sharedstrings;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.*;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class SharedStringsMixinTargetsTest {
    private static final String PACKAGE = "ferritealloy/mixin/sharedstrings/";
    private static final List<String> MIXINS = List.of(
            "AdvancementMixin", "AdvancementProgressMixin", "IdentifierMixin", "LocaleSubtagsMixin"
    );

    private static ClassNode read(String internalName) throws IOException {
        try (InputStream in = SharedStringsMixinTargetsTest.class.getClassLoader()
                .getResourceAsStream(internalName + ".class")) {
            assertNotNull(in, "class not on the test classpath: " + internalName);
            ClassNode node = new ClassNode();
            new ClassReader(in).accept(node, 0);
            return node;
        }
    }

    private static List<AnnotationNode> annotations(List<AnnotationNode> visible, List<AnnotationNode> invisible) {
        List<AnnotationNode> all = new ArrayList<>();
        if (visible != null) all.addAll(visible);
        if (invisible != null) all.addAll(invisible);
        return all;
    }

    private static Object value(AnnotationNode annotation, String name) {
        for (int i = 0; i < annotation.values.size(); i += 2) {
            if (annotation.values.get(i).equals(name)) return annotation.values.get(i + 1);
        }
        return null;
    }

    @Test
    public void everyInjectorFindsItsTarget() throws IOException {
        int handlers = 0;
        for (String mixinName : MIXINS) {
            ClassNode mixin = read(PACKAGE + mixinName);
            AnnotationNode mixinAnnotation = annotations(mixin.visibleAnnotations, mixin.invisibleAnnotations)
                    .stream().filter(a -> a.desc.equals("Lorg/spongepowered/asm/mixin/Mixin;")).findFirst()
                    .orElseThrow();
            @SuppressWarnings("unchecked")
            List<Type> targets = (List<Type>) value(mixinAnnotation, "value");
            assertEquals(1, targets.size(), mixinName);
            ClassNode target = read(targets.get(0).getInternalName());

            for (MethodNode handler : mixin.methods) {
                AnnotationNode modifyArg = annotations(handler.visibleAnnotations, handler.invisibleAnnotations)
                        .stream().filter(a -> a.desc.equals("Lorg/spongepowered/asm/mixin/injection/ModifyArg;"))
                        .findFirst().orElse(null);
                if (modifyArg == null) continue;
                handlers++;
                String where = mixinName + "." + handler.name;
                @SuppressWarnings("unchecked")
                List<String> methods = (List<String>) value(modifyArg, "method");
                AnnotationNode at = (AnnotationNode) value(modifyArg, "at");
                assertEquals("INVOKE", value(at, "value"), where);
                String call = (String) value(at, "target");
                int index = (Integer) value(modifyArg, "index");

                String owner = call.substring(1, call.indexOf(';'));
                String name = call.substring(call.indexOf(';') + 1, call.indexOf('('));
                String desc = call.substring(call.indexOf('('));
                Type[] callArgs = Type.getArgumentTypes(desc);
                assertTrue(index < callArgs.length, where + ": index " + index + " out of range");
                Type[] handlerArgs = Type.getArgumentTypes(handler.desc);
                assertEquals(1, handlerArgs.length, where);
                assertEquals(callArgs[index], handlerArgs[0], where + ": parameter type");
                assertEquals(callArgs[index], Type.getReturnType(handler.desc), where + ": return type");

                for (String methodName : methods) {
                    List<MethodNode> candidates = target.methods.stream()
                            .filter(m -> m.name.equals(methodName)).toList();
                    assertEquals(1, candidates.size(), where + ": methods named " + methodName + " in " + target.name);
                    MethodNode method = candidates.get(0);
                    assertEquals((method.access & Opcodes.ACC_STATIC) != 0, (handler.access & Opcodes.ACC_STATIC) != 0,
                            where + ": handler must be static exactly when " + methodName + " is");
                    int calls = 0;
                    for (AbstractInsnNode insn : method.instructions) {
                        if (insn instanceof MethodInsnNode invoke && invoke.owner.equals(owner)
                                && invoke.name.equals(name) && invoke.desc.equals(desc)) {
                            calls++;
                        }
                    }
                    assertTrue(calls > 0, where + ": no call to " + call + " in " + target.name + "." + methodName);
                }
            }
        }
        assertEquals(5, handlers, "number of @ModifyArg handlers checked");
    }

    @Test
    public void advancementProgressMapConstructorOnlyStoresTheMap() throws IOException {
        ClassNode target = read("net/minecraft/advancements/AdvancementProgress");
        List<MethodNode> constructors = target.methods.stream()
                .filter(m -> m.name.equals("<init>") && m.desc.equals("(Ljava/util/Map;)V")).toList();
        assertEquals(1, constructors.size());
        assertTrue(target.fields.stream().anyMatch(f -> f.name.equals("criteria") && f.desc.equals("Ljava/util/Map;")));
        int stores = 0;
        for (AbstractInsnNode insn : constructors.get(0).instructions) {
            if (insn instanceof org.objectweb.asm.tree.FieldInsnNode field && field.getOpcode() == Opcodes.PUTFIELD
                    && field.name.equals("criteria")) {
                stores++;
            } else if (insn instanceof MethodInsnNode invoke) {
                assertEquals("<init>", invoke.name, "the constructor only calls super()");
            }
        }
        assertEquals(1, stores);
    }

    @Test
    public void mixinConfigListsEveryMixin() throws IOException {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("ferritealloy.sharedstrings.mixin.json")) {
            assertNotNull(in);
            String json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            for (String mixin : MIXINS) assertTrue(json.contains("\"" + mixin + "\""), mixin);
            assertTrue(json.contains("\"ferritealloy.mixin.sharedstrings.Config\""));
        }
    }
}
