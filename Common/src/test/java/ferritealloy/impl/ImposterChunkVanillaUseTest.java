package ferritealloy.impl;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.Opcode;
import java.lang.classfile.instruction.FieldInstruction;
import java.lang.classfile.instruction.InvokeDynamicInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.constant.DirectMethodHandleDesc;
import java.net.JarURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

public class ImposterChunkVanillaUseTest {
    private static final String PKG = "net/minecraft/world/level/chunk/";
    private static final String CHUNK_ACCESS = PKG + "ChunkAccess";
    private static final String PROTO_CHUNK = PKG + "ProtoChunk";
    private static final String IMPOSTER = PKG + "ImposterProtoChunk";
    private static final String LEVEL_CHUNK = PKG + "LevelChunk";
    private static final List<String> SUPERS = List.of(PROTO_CHUNK, CHUNK_ACCESS);
    private static final Map<String, String> FIELDS = Map.of(
            "sections", "[Lnet/minecraft/world/level/chunk/LevelChunkSection;",
            "skyLightSources", "Lnet/minecraft/world/level/lighting/ChunkSkyLightSources;"
    );

    private static final Set<String> OVERRIDDEN_BY_MIXIN = Set.of("collectBiomesInPalette(Ljava/util/Set;)Ljava/util/Set;");

    private static final Map<String, ClassModel> CHUNK_CLASSES = new HashMap<>();
    private static final Set<String> FIELD_USER_CLASSES = new TreeSet<>();
    private static int classesRead;

    @BeforeAll
    static void scanGame() throws IOException {
        URL url = ClassLoader.getSystemResource(CHUNK_ACCESS + ".class");
        assertNotNull(url, "Minecraft classes are not on the test classpath");
        if (url.openConnection() instanceof JarURLConnection jar) {
            try (JarFile file = new JarFile(Path.of(java.net.URI.create(jar.getJarFileURL().toString())).toFile())) {
                for (JarEntry entry : Collections.list(file.entries())) {
                    if (entry.getName().startsWith("net/minecraft/") && entry.getName().endsWith(".class")) {
                        try (InputStream in = file.getInputStream(entry)) {
                            scan(in.readAllBytes());
                        }
                    }
                }
            }
        } else {
            Path root = Path.of(java.net.URI.create(url.toString()));
            for (int i = 0; i < CHUNK_ACCESS.split("/").length; i++) {
                root = root.getParent();
            }
            try (Stream<Path> files = Files.walk(root.resolve("net/minecraft"))) {
                for (Path p : (Iterable<Path>) files.filter(f -> f.toString().endsWith(".class"))::iterator) {
                    scan(Files.readAllBytes(p));
                }
            }
        }
        assertTrue(classesRead > 1000, "only " + classesRead + " game classes found");
        for (String name : List.of(CHUNK_ACCESS, PROTO_CHUNK, IMPOSTER)) {
            assertNotNull(CHUNK_CLASSES.get(name), name + " not found");
        }
    }

    private static void scan(byte[] bytes) {
        ClassModel model = ClassFile.of().parse(bytes);
        classesRead++;
        String owner = model.thisClass().asInternalName();
        if (owner.equals(CHUNK_ACCESS) || owner.equals(PROTO_CHUNK) || owner.equals(IMPOSTER)) {
            CHUNK_CLASSES.put(owner, model);
        }
        for (MethodModel method : model.methods()) {
            method.code().ifPresent(code -> code.forEach(element -> {
                if (element instanceof FieldInstruction field && isSharedField(field)) {
                    FIELD_USER_CLASSES.add(owner);
                }
            }));
        }
    }

    private static boolean isSharedField(FieldInstruction field) {
        return field.owner().asInternalName().startsWith(PKG)
                && field.type().stringValue().equals(FIELDS.get(field.name().stringValue()));
    }

    private static String key(MethodModel method) {
        return method.methodName().stringValue() + method.methodType().stringValue();
    }

    private static boolean isConstructor(MethodModel method) {
        return method.methodName().stringValue().startsWith("<");
    }

    private static boolean declares(String className, String methodKey) {
        return CHUNK_CLASSES.get(className).methods().stream().anyMatch(m -> key(m).equals(methodKey));
    }

    private static String resolve(String start, String methodKey) {
        List<String> chain = start.equals(IMPOSTER) ? List.of(IMPOSTER, PROTO_CHUNK, CHUNK_ACCESS)
                : start.equals(PROTO_CHUNK) ? SUPERS : List.of(CHUNK_ACCESS);
        for (String c : chain) {
            if (declares(c, methodKey)) {
                return c;
            }
        }
        return null;
    }

    private static Set<String> methodsReachingTheFields() {
        Set<String> reaching = new TreeSet<>();
        boolean changed = true;
        while (changed) {
            changed = false;
            for (String owner : SUPERS) {
                for (MethodModel method : CHUNK_CLASSES.get(owner).methods()) {
                    String id = owner + "." + key(method);
                    if (!isConstructor(method) && !reaching.contains(id) && reaches(method, reaching, false)) {
                        reaching.add(id);
                        changed = true;
                    }
                }
            }
        }
        return reaching;
    }

    private static boolean reaches(MethodModel method, Set<String> reaching, boolean asImposter) {
        boolean[] found = {false};
        method.code().ifPresent(code -> code.forEach(element -> {
            if (element instanceof FieldInstruction field && isSharedField(field)) {
                found[0] = true;
            } else if (element instanceof InvokeInstruction invoke) {
                String owner = invoke.owner().asInternalName();
                if (!owner.equals(CHUNK_ACCESS) && !owner.equals(PROTO_CHUNK) && !owner.equals(IMPOSTER)) {
                    return;
                }
                String methodKey = invoke.name().stringValue() + invoke.type().stringValue();
                boolean virtual = invoke.opcode() == Opcode.INVOKEVIRTUAL || invoke.opcode() == Opcode.INVOKEINTERFACE;
                if (virtual && asImposter) {
                    return;
                }
                String target = resolve(virtual ? IMPOSTER : owner, methodKey);
                if (target != null && reaching.contains(target + "." + methodKey)) {
                    found[0] = true;
                }
            } else if (element instanceof InvokeDynamicInstruction indy) {
                for (var arg : indy.bootstrapArgs()) {
                    if (arg instanceof DirectMethodHandleDesc handle) {
                        String owner = handle.owner().descriptorString();
                        owner = owner.substring(1, owner.length() - 1);
                        String target = owner + "." + handle.methodName() + handle.lookupDescriptor();
                        if (reaching.contains(target)) {
                            found[0] = true;
                        }
                    }
                }
            }
        }));
        return found[0];
    }

    @Test
    void theFieldsAreReachedFromTheExpectedMethods() {
        assertEquals(
                new TreeSet<>(Set.of(
                        CHUNK_ACCESS + ".getSections()[Lnet/minecraft/world/level/chunk/LevelChunkSection;",
                        CHUNK_ACCESS + ".getSkyLightSources()Lnet/minecraft/world/level/lighting/ChunkSkyLightSources;",
                        CHUNK_ACCESS + ".initializeLightSources()V",
                        CHUNK_ACCESS + ".getBiome(III)Lnet/minecraft/core/Holder;",
                        CHUNK_ACCESS + ".collectBiomesInPalette(Ljava/util/Set;)Ljava/util/Set;",
                        PROTO_CHUNK + ".getBiome(III)Lnet/minecraft/core/Holder;",
                        PROTO_CHUNK + ".setBlockState(Lnet/minecraft/core/BlockPos;"
                                + "Lnet/minecraft/world/level/block/state/BlockState;I)"
                                + "Lnet/minecraft/world/level/block/state/BlockState;"
                )),
                methodsReachingTheFields()
        );
    }

    @Test
    void everyMethodReachingTheFieldsIsOverriddenByTheImposter() {
        Set<String> notOverridden = new TreeSet<>();
        for (String id : methodsReachingTheFields()) {
            String methodKey = id.substring(id.indexOf('.') + 1);
            if (!declares(IMPOSTER, methodKey) && !OVERRIDDEN_BY_MIXIN.contains(methodKey)) {
                notOverridden.add(id);
            }
        }
        assertEquals(Set.of(), notOverridden);
    }

    @Test
    void theMixinDeclaresTheOverridesCountedOn() throws IOException {
        String mixin = "ferritealloy/mixin/imposterchunks/ImposterProtoChunkMixin.class";
        try (InputStream in = ImposterChunkVanillaUseTest.class.getClassLoader().getResourceAsStream(mixin)) {
            assertNotNull(in, mixin + " not found");
            ClassModel model = ClassFile.of().parse(in.readAllBytes());
            for (String methodKey : OVERRIDDEN_BY_MIXIN) {
                assertTrue(model.methods().stream().anyMatch(m -> key(m).equals(methodKey)
                                && m.flags().has(java.lang.reflect.AccessFlag.PUBLIC)
                                && !m.flags().has(java.lang.reflect.AccessFlag.STATIC)),
                        "ImposterProtoChunkMixin doesn't override " + methodKey);
            }
        }
    }

    @Test
    void theImposterNeverReachesTheFieldsItself() {
        Set<String> reaching = methodsReachingTheFields();
        Set<String> offenders = new TreeSet<>();
        for (MethodModel method : CHUNK_CLASSES.get(IMPOSTER).methods()) {
            if (!isConstructor(method) && reaches(method, reaching, true)) {
                offenders.add(IMPOSTER + "." + key(method));
            }
        }
        assertEquals(Set.of(), offenders);
    }

    @Test
    void onlyTheChunkClassesTouchTheFields() {
        assertEquals(new TreeSet<>(Set.of(CHUNK_ACCESS, PROTO_CHUNK, LEVEL_CHUNK)), FIELD_USER_CLASSES);
    }
}
