package ferritealloy.impl;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.classfile.Attributes;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.instruction.InvokeInstruction;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

public class SingleplayerSharingVanillaUseTest {
    private static final String CONTAINER = "net/minecraft/world/level/chunk/PalettedContainer";
    private static final String DATA_LAYER = "net/minecraft/world/level/chunk/DataLayer";
    private static final String LIGHTING = "net/minecraft/world/level/lighting/";

    private static ClassModel read(String internalName) {
        try (InputStream in = ClassLoader.getSystemResourceAsStream(internalName + ".class")) {
            assertNotNull(in, internalName + " is not on the test classpath");
            return ClassFile.of().parse(in.readAllBytes());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Map<String, Set<String>> calls(Collection<ClassModel> classes, Set<String> owners, Set<String> names) {
        Map<String, Set<String>> result = new TreeMap<>();
        for (ClassModel model : classes) {
            String owner = model.thisClass().asInternalName();
            for (MethodModel method : model.methods()) {
                method.code().ifPresent(code -> code.elementStream().forEach(e -> {
                    if (e instanceof InvokeInstruction call && owners.contains(call.owner().asInternalName())
                            && names.contains(call.name().stringValue())) {
                        String key = owner.substring(owner.lastIndexOf('/') + 1) + "." + method.methodName().stringValue();
                        result.computeIfAbsent(key, k -> new TreeSet<>()).add(call.name().stringValue());
                    }
                }));
            }
        }
        return result;
    }

    @Test
    void onlyTheHookedMethodsChangeSectionDataInPlace() {
        ClassModel container = read(CONTAINER);
        var data = container.fields().stream().filter(f -> f.fieldName().equalsString("data")).findFirst().orElseThrow();
        assertTrue((data.flags().flagsMask() & ClassFile.ACC_PRIVATE) != 0, "data can be reached from other classes");
        List<ClassModel> nest = new ArrayList<>(List.of(container));
        container.findAttribute(Attributes.nestMembers()).orElseThrow().nestMembers()
                .forEach(member -> nest.add(read(member.asInternalName())));

        assertEquals(Map.ofEntries(
                Map.entry("PalettedContainer.getAndSet", Set.of("idFor", "getAndSet")),
                Map.entry("PalettedContainer.set", Set.of("idFor", "set")),
                Map.entry("PalettedContainer.read", Set.of("read", "getRaw")),
                Map.entry("PalettedContainer.fillUnchecked", Set.of("idFor", "set")),
                Map.entry("PalettedContainer$Data.copyFrom", Set.of("idFor", "set")),
                Map.entry("PalettedContainer.onResize", Set.of("copyFrom", "idFor")),
                Map.entry("PalettedContainer.<init>", Set.of("idFor")),
                Map.entry("PalettedContainer.reencodeContents", Set.of("idFor")),
                Map.entry("PalettedContainer.pack", Set.of("getRaw")),
                Map.entry("PalettedContainer$Data.getSerializedSize", Set.of("getRaw")),
                Map.entry("PalettedContainer$Data.write", Set.of("getRaw"))
        ), calls(
                nest,
                Set.of("net/minecraft/util/BitStorage", "net/minecraft/util/SimpleBitStorage",
                        "net/minecraft/world/level/chunk/Palette", CONTAINER + "$Data"),
                Set.of("copyFrom", "set", "getAndSet", "getRaw", "idFor", "read")
        ));
    }

    @Test
    void lightIsOnlyWrittenThroughTheHookedMethods() {
        List<ClassModel> classes = new ArrayList<>();
        for (String name : List.of("LightEngine", "SkyLightEngine", "BlockLightEngine", "LayerLightSectionStorage",
                "SkyLightSectionStorage", "BlockLightSectionStorage", "DataLayerStorageMap")) {
            classes.add(read(LIGHTING + name));
        }
        Set<String> writers = new TreeSet<>(calls(classes, Set.of(DATA_LAYER), Set.of("set", "fill")).keySet());
        assertTrue(writers.remove("LayerLightSectionStorage.setStoredLevel"), "setStoredLevel no longer writes light");
        assertFalse(writers.isEmpty());
        Set<String> owners = new HashSet<>();
        classes.forEach(c -> owners.add(c.thisClass().asInternalName()));
        Set<String> throughHook = calls(classes, owners, Set.of("getDataLayerToWrite")).keySet();
        assertTrue(throughHook.containsAll(writers), writers + " should all be in " + throughHook);
        assertEquals(Set.of("SkyLightSectionStorage.repeatFirstLayer"),
                calls(classes, Set.of(DATA_LAYER), Set.of("getData")).keySet());
    }
}
