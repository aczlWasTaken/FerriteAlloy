package ferritealloy.impl;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.classfile.Attributes;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.CodeElement;
import java.lang.classfile.FieldModel;
import java.lang.classfile.Instruction;
import java.lang.classfile.MethodModel;
import java.lang.classfile.Opcode;
import java.lang.classfile.instruction.FieldInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

public class PendingTicksVanillaUseTest {
    private static final String LEVEL_CHUNK_TICKS = "net/minecraft/world/ticks/LevelChunkTicks";
    private static final String LIST_INIT = "<init>(Ljava/util/List;)V";

    private static ClassModel read(String internalName) {
        try (InputStream in = ClassLoader.getSystemResourceAsStream(internalName + ".class")) {
            assertNotNull(in, internalName + " is not on the test classpath");
            return ClassFile.of().parse(in.readAllBytes());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static List<ClassModel> nest() {
        ClassModel model = read(LEVEL_CHUNK_TICKS);
        List<ClassModel> nest = new ArrayList<>(List.of(model));
        model.findAttribute(Attributes.nestMembers()).ifPresent(
                members -> members.nestMembers().forEach(member -> nest.add(read(member.asInternalName())))
        );
        return nest;
    }

    private static String key(ClassModel owner, MethodModel method) {
        String name = method.methodName().stringValue();
        String prefix = owner.thisClass().asInternalName().equals(LEVEL_CHUNK_TICKS) ? "" : owner.thisClass().asInternalName() + ".";
        return prefix + (name.equals("<init>") ? name + method.methodType().stringValue() : name);
    }

    private static Map<String, Set<String>> fieldUse(String field, String fieldType) {
        Map<String, Set<String>> use = new TreeMap<>();
        for (ClassModel model : nest()) {
            for (MethodModel method : model.methods()) {
                if (method.code().isEmpty()) continue;
                List<CodeElement> code = method.code().get().elementList();
                for (int i = 0; i < code.size(); i++) {
                    if (!(code.get(i) instanceof FieldInstruction f) || !f.name().equalsString(field)
                            || !f.owner().asInternalName().equals(LEVEL_CHUNK_TICKS)) {
                        continue;
                    }
                    Set<String> calls = use.computeIfAbsent(key(model, method), k -> new TreeSet<>());
                    if (f.opcode() == Opcode.PUTFIELD) {
                        calls.add("put");
                    } else {
                        calls.add(nextUse(code, i, fieldType));
                    }
                }
            }
        }
        return use;
    }

    private static String nextUse(List<CodeElement> code, int start, String fieldType) {
        for (int i = start + 1; i < code.size(); i++) {
            CodeElement element = code.get(i);
            if (element instanceof InvokeInstruction invoke && invoke.owner().asInternalName().equals(fieldType)) {
                return invoke.name().stringValue();
            }
            if (element instanceof Instruction insn) {
                switch (insn.opcode()) {
                    case IFNULL, IFNONNULL -> {
                        return "nullcheck";
                    }
                    case ARETURN, ASTORE, ASTORE_0, ASTORE_1, ASTORE_2, ASTORE_3, PUTFIELD, PUTSTATIC, AASTORE -> {
                        return "handed out";
                    }
                    default -> {
                    }
                }
            }
        }
        return "unused";
    }

    @Test
    void theFieldsArePrivate() {
        for (String name : List.of("pendingTicks", "ticksPerPosition", "tickQueue")) {
            FieldModel field = read(LEVEL_CHUNK_TICKS).fields().stream()
                    .filter(f -> f.fieldName().equalsString(name))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError(name + " is gone"));
            assertTrue((field.flags().flagsMask() & ClassFile.ACC_PRIVATE) != 0, name + " is not private");
        }
    }

    @Test
    void thePendingListIsOnlyRead() {
        assertEquals(Map.of(
                LIST_INIT, Set.of("put"),
                "count", Set.of("nullcheck", "size"),
                "pack", Set.of("nullcheck", "addAll"),
                "unpack", Set.of("nullcheck", "size", "iterator", "put")
        ), fieldUse("pendingTicks", "java/util/List"));
    }

    @Test
    void theDuplicateCheckIsOnlyUsedByTheHookedMethodsAndRemovals() {
        assertEquals(Map.of(
                "<init>()V", Set.of("put"),
                LIST_INIT, Set.of("put", "add"),
                "schedule", Set.of("add"),
                "hasScheduledTick", Set.of("contains"),
                "poll", Set.of("remove"),
                "removeIf", Set.of("remove")
        ), fieldUse("ticksPerPosition", "java/util/Set"));
    }

    @Test
    void ticksOnlyReachTheQueueThroughScheduleAndUnpack() {
        Map<String, Set<String>> queue = fieldUse("tickQueue", "java/util/Queue");
        Set<String> adders = new TreeSet<>();
        queue.forEach((method, calls) -> {
            if (calls.contains("add") || calls.contains("offer") || calls.contains("addAll")) adders.add(method);
        });
        assertEquals(Set.of("scheduleUnchecked"), adders);

        Set<String> callers = new TreeSet<>();
        for (MethodModel method : read(LEVEL_CHUNK_TICKS).methods()) {
            method.code().ifPresent(code -> code.elementStream().forEach(e -> {
                if (e instanceof InvokeInstruction invoke && invoke.name().equalsString("scheduleUnchecked")) {
                    callers.add(method.methodName().stringValue());
                }
            }));
        }
        assertEquals(Set.of("schedule", "unpack"), callers);
    }

    @Test
    void theListConstructorAddsOneProbePerTick() {
        MethodModel ctor = read(LEVEL_CHUNK_TICKS).methods().stream()
                .filter(m -> m.methodName().equalsString("<init>") && m.methodType().equalsString("(Ljava/util/List;)V"))
                .findFirst().orElseThrow();
        long adds = ctor.code().orElseThrow().elementStream()
                .filter(e -> e instanceof InvokeInstruction invoke && invoke.owner().asInternalName().equals("java/util/Set")
                        && invoke.name().equalsString("add"))
                .count();
        assertEquals(1, adds);
    }
}
