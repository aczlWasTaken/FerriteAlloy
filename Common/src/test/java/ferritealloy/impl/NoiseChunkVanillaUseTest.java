package ferritealloy.impl;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.instruction.FieldInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.net.JarURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

public class NoiseChunkVanillaUseTest {
    private static final String CHUNK_ACCESS = "net/minecraft/world/level/chunk/ChunkAccess";
    private static final String NOISE_CHUNK_DESC = "Lnet/minecraft/world/level/levelgen/NoiseChunk;";
    private static final String GENERATOR = "net/minecraft/world/level/chunk/ChunkGenerator";
    private static final String NOISE_GENERATOR = "net/minecraft/world/level/levelgen/NoiseBasedChunkGenerator";
    private static final String TASKS = "net/minecraft/world/level/chunk/status/ChunkStatusTasks";

    private static final Map<String, Set<String>> CALLERS = new HashMap<>();
    private static final Set<String> NOISE_CHUNK_FIELD_USERS = new TreeSet<>();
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
            Path classFile = Path.of(java.net.URI.create(url.toString()));
            Path root = classFile;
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
    }

    private static void scan(byte[] bytes) {
        ClassModel model = ClassFile.of().parse(bytes);
        classesRead++;
        String owner = model.thisClass().asInternalName();
        for (MethodModel method : model.methods()) {
            String caller = owner + "." + method.methodName().stringValue();
            method.code().ifPresent(code -> code.forEach(element -> {
                if (element instanceof InvokeInstruction invoke) {
                    String target = invoke.owner().asInternalName() + "." + invoke.name().stringValue();
                    CALLERS.computeIfAbsent(target, k -> new TreeSet<>()).add(caller);
                    if (invoke.name().stringValue().equals("getOrCreateNoiseChunk")) {
                        CALLERS.computeIfAbsent("*.getOrCreateNoiseChunk", k -> new TreeSet<>()).add(caller);
                    }
                } else if (element instanceof FieldInstruction field
                        && field.name().stringValue().equals("noiseChunk")
                        && field.type().stringValue().equals(NOISE_CHUNK_DESC)
                        && field.owner().asInternalName().startsWith("net/minecraft/world/level/chunk/")) {
                    NOISE_CHUNK_FIELD_USERS.add(caller);
                }
            }));
        }
    }

    private static Set<String> callersOf(String target) {
        return CALLERS.getOrDefault(target, Set.of());
    }

    @Test
    void onlyGetOrCreateNoiseChunkTouchesTheField() {
        assertEquals(Set.of(CHUNK_ACCESS + ".getOrCreateNoiseChunk"), NOISE_CHUNK_FIELD_USERS);
    }

    @Test
    void onlyTheGeneratorsEarlyStepsAskForTheNoiseChunk() {
        assertEquals(
                Set.of(
                        NOISE_GENERATOR + ".doCreateBiomes",
                        NOISE_GENERATOR + ".doFill",
                        NOISE_GENERATOR + ".buildSurface",
                        NOISE_GENERATOR + ".applyCarvers"
                ),
                callersOf("*.getOrCreateNoiseChunk")
        );
    }

    @Test
    void theGeneratorStepsRunOnlyInTheirStatusTasks() {
        Map<String, String> stepToTask = Map.of(
                "createBiomes", "generateBiomes",
                "fillFromNoise", "generateNoise",
                "buildSurface", "generateSurface",
                "applyCarvers", "generateCarvers"
        );
        stepToTask.forEach((step, task) -> {
            Set<String> outside = new TreeSet<>();
            for (String owner : List.of(GENERATOR, NOISE_GENERATOR)) {
                for (String caller : callersOf(owner + "." + step)) {
                    if (!caller.startsWith(NOISE_GENERATOR + ".")) {
                        outside.add(caller);
                    }
                }
            }
            assertEquals(Set.of(TASKS + "." + task), outside, step);
        });
    }

    @Test
    void theGeneratorsPrivateNoiseCodeIsOnlyReachedFromThoseSteps() {
        assertOnlyCalledFromLambdaOf("doCreateBiomes", "createBiomes");
        assertOnlyCalledFromLambdaOf("doFill", "fillFromNoise");
    }

    @Test
    void blendersAreOnlyMadeBehindTheOldChunkGate() {
        assertEquals(
                Set.of(TASKS + ".generateBiomes", TASKS + ".generateNoise", NOISE_GENERATOR + ".buildSurface",
                        NOISE_GENERATOR + ".lambda$applyCarvers$1"),
                callersOf("net/minecraft/world/level/levelgen/blending/Blender.of")
        );
        assertEquals(
                Set.of("net/minecraft/world/level/levelgen/blending/Blender.of"),
                callersOf("net/minecraft/server/level/WorldGenRegion.isOldChunkAround")
        );
        assertEquals(
                Set.of("net/minecraft/server/level/WorldGenRegion.isOldChunkAround"),
                callersOf("net/minecraft/server/level/ChunkMap.isOldChunkAround")
        );
    }

    private static void assertOnlyCalledFromLambdaOf(String method, String step) {
        Set<String> callers = callersOf(NOISE_GENERATOR + "." + method);
        assertFalse(callers.isEmpty(), method + " has no callers");
        for (String caller : callers) {
            assertTrue(caller.startsWith(NOISE_GENERATOR + ".lambda$" + step + "$"), method + " called from " + caller);
        }
    }
}
