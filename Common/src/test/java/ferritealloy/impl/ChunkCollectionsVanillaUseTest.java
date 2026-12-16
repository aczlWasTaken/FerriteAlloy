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
import java.lang.classfile.MethodModel;
import java.lang.classfile.Opcode;
import java.lang.classfile.instruction.FieldInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

public class ChunkCollectionsVanillaUseTest {
    private static final String LEVEL_CHUNK_TICKS = "net/minecraft/world/ticks/LevelChunkTicks";
    private static final String PROTO_CHUNK_TICKS = "net/minecraft/world/ticks/ProtoChunkTicks";
    private static final String LEVEL_CHUNK = "net/minecraft/world/level/chunk/LevelChunk";
    private static final String CHUNK_ACCESS = "net/minecraft/world/level/chunk/ChunkAccess";
    private static final String LEVEL_CHUNK_INIT = "(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/ChunkPos;"
            + "Lnet/minecraft/world/level/chunk/UpgradeData;Lnet/minecraft/world/ticks/LevelChunkTicks;"
            + "Lnet/minecraft/world/ticks/LevelChunkTicks;J[Lnet/minecraft/world/level/chunk/LevelChunkSection;"
            + "Lnet/minecraft/world/level/chunk/LevelChunk$PostLoadProcessor;"
            + "Lnet/minecraft/world/level/levelgen/blending/BlendingData;)V";
    private static final String CUSTOM_SET = "it/unimi/dsi/fastutil/objects/ObjectOpenCustomHashSet";
    private static final String STRATEGY_INIT = "(Lit/unimi/dsi/fastutil/Hash$Strategy;)V";

    private record Target(String owner, String name, String type, Set<String> allowedCalls) {}

    private static final List<Target> TARGETS = List.of(
            new Target(LEVEL_CHUNK_TICKS, "ticksPerPosition", "java/util/Set", Set.of("add", "remove", "contains")),
            new Target(LEVEL_CHUNK_TICKS, "tickQueue", "java/util/Queue", null),
            new Target(PROTO_CHUNK_TICKS, "ticksPerPosition", "java/util/Set", Set.of("add", "remove", "contains")),
            new Target(LEVEL_CHUNK, "gameEventListenerRegistrySections", "it/unimi/dsi/fastutil/ints/Int2ObjectMap",
                    Set.of("computeIfAbsent", "remove"))
    );

    private static ClassModel read(String internalName) {
        try (InputStream in = ClassLoader.getSystemResourceAsStream(internalName + ".class")) {
            assertNotNull(in, internalName + " is not on the test classpath");
            return ClassFile.of().parse(in.readAllBytes());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static List<ClassModel> nest(String internalName) {
        ClassModel model = read(internalName);
        List<ClassModel> nest = new ArrayList<>(List.of(model));
        model.findAttribute(Attributes.nestMembers()).ifPresent(
                members -> members.nestMembers().forEach(member -> nest.add(read(member.asInternalName())))
        );
        return nest;
    }

    private static MethodModel method(ClassModel model, String name, String descriptor) {
        return model.methods().stream()
                .filter(m -> m.methodName().equalsString(name) && m.methodType().equalsString(descriptor))
                .findFirst()
                .orElseThrow(() -> new AssertionError(model.thisClass().asInternalName() + "." + name + descriptor
                        + " is gone"));
    }

    private static long constructorCalls(MethodModel method, String owner, String descriptor) {
        return method.code().orElseThrow().elementStream()
                .filter(e -> e instanceof InvokeInstruction invoke && invoke.opcode() == Opcode.INVOKESPECIAL
                        && invoke.owner().asInternalName().equals(owner) && invoke.name().equalsString("<init>")
                        && invoke.type().equalsString(descriptor))
                .count();
    }

    @Test
    void theConstructorCallsTheMixinsWrapAreThere() {
        ClassModel levelChunkTicks = read(LEVEL_CHUNK_TICKS);
        for (String init : List.of("()V", "(Ljava/util/List;)V")) {
            MethodModel ctor = method(levelChunkTicks, "<init>", init);
            assertEquals(1, constructorCalls(ctor, "java/util/PriorityQueue", "(Ljava/util/Comparator;)V"), init);
            assertEquals(1, constructorCalls(ctor, CUSTOM_SET, STRATEGY_INIT), init);
        }
        assertEquals(1, constructorCalls(method(read(PROTO_CHUNK_TICKS), "<init>", "()V"), CUSTOM_SET, STRATEGY_INIT));
        assertEquals(1, constructorCalls(method(read(LEVEL_CHUNK), "<init>", LEVEL_CHUNK_INIT),
                "it/unimi/dsi/fastutil/ints/Int2ObjectOpenHashMap", "()V"));

        List<MethodModel> ctors = read(CHUNK_ACCESS).methods().stream()
                .filter(m -> m.methodName().equalsString("<init>")).toList();
        assertEquals(1, ctors.size());
        assertEquals(1, constructorCalls(ctors.getFirst(), "it/unimi/dsi/fastutil/objects/Object2ObjectOpenHashMap", "()V"));
        MethodTypeDesc type = ctors.getFirst().methodTypeSymbol();
        ClassDesc heightAccessor = ClassDesc.ofInternalName("net/minecraft/world/level/LevelHeightAccessor");
        assertEquals(1, type.parameterList().stream().filter(heightAccessor::equals).count());
    }

    @Test
    void theFieldsArePrivateAndHaveTheExpectedTypes() {
        for (Target target : TARGETS) {
            FieldModel field = read(target.owner).fields().stream()
                    .filter(f -> f.fieldName().equalsString(target.name))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError(target.owner + "." + target.name + " is gone"));
            assertTrue((field.flags().flagsMask() & ClassFile.ACC_PRIVATE) != 0, target.name + " is not private");
            assertEquals("L" + target.type + ";", field.fieldType().stringValue(), target.name);
        }
    }

    @Test
    void theHashSetsAndMapsAreOnlyAskedForSingleEntries() {
        for (Target target : TARGETS) {
            Set<String> calls = new TreeSet<>();
            int reads = 0;
            for (ClassModel model : nest(target.owner)) {
                for (MethodModel method : model.methods()) {
                    if (method.code().isEmpty()) continue;
                    List<CodeElement> code = method.code().get().elementList();
                    for (int i = 0; i < code.size(); i++) {
                        if (!(code.get(i) instanceof FieldInstruction field) || !field.name().equalsString(target.name)
                                || !field.owner().asInternalName().equals(target.owner)
                                || field.opcode() != Opcode.GETFIELD) {
                            continue;
                        }
                        reads++;
                        calls.add(callOnField(code, i, target, model.thisClass().asInternalName() + "."
                                + method.methodName().stringValue()));
                    }
                }
            }
            assertTrue(reads > 0, target.name + " is never read any more");
            if (target.allowedCalls != null) {
                assertTrue(target.allowedCalls.containsAll(calls), target.owner + "." + target.name + ": " + calls);
            }
        }
    }

    private static String callOnField(List<CodeElement> code, int start, Target target, String where) {
        for (int i = start + 1; i < code.size(); i++) {
            CodeElement element = code.get(i);
            if (element instanceof InvokeInstruction invoke && invoke.owner().asInternalName().equals(target.type)) {
                return invoke.name().stringValue();
            }
            if (target.allowedCalls == null && element instanceof InvokeInstruction copy
                    && copy.owner().asInternalName().equals("java/util/ArrayList")
                    && copy.name().stringValue().equals("<init>")
                    && copy.type().stringValue().equals("(Ljava/util/Collection;)V")) {
                return "copied into an ArrayList";
            }
            if (element instanceof java.lang.classfile.Instruction insn) {
                switch (insn.opcode()) {
                    case ARETURN, ASTORE, ASTORE_0, ASTORE_1, ASTORE_2, ASTORE_3, PUTFIELD, PUTSTATIC, AASTORE ->
                            fail(target.name + " is handed out in " + where);
                    default -> {
                    }
                }
            }
        }
        throw new AssertionError(target.name + " is read without a call in " + where);
    }
}
