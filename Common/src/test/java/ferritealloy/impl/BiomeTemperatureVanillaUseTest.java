package ferritealloy.impl;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.classfile.Attributes;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.Instruction;
import java.lang.classfile.MethodModel;
import java.lang.classfile.Opcode;
import java.lang.classfile.instruction.FieldInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.classfile.instruction.LoadInstruction;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

public class BiomeTemperatureVanillaUseTest {
    private static final String BIOME = "net/minecraft/world/level/biome/Biome";
    private static final String BLOCK_POS = "net/minecraft/core/BlockPos";
    private static final String MAP = "it/unimi/dsi/fastutil/longs/Long2FloatLinkedOpenHashMap";
    private static final String TEMPERATURE_DESC = "(L" + BLOCK_POS + ";I)F";

    private static ClassModel read(String internalName) {
        try (InputStream in = ClassLoader.getSystemResourceAsStream(internalName + ".class")) {
            assertNotNull(in, internalName + " is not on the test classpath");
            return ClassFile.of().parse(in.readAllBytes());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static List<ClassModel> biomeNest() {
        ClassModel biome = read(BIOME);
        List<ClassModel> nest = new ArrayList<>(List.of(biome));
        biome.findAttribute(Attributes.nestMembers()).ifPresent(
                members -> members.nestMembers().forEach(member -> nest.add(read(member.asInternalName())))
        );
        return nest;
    }

    private static MethodModel getTemperature() {
        return read(BIOME).methods().stream()
                .filter(m -> m.methodName().equalsString("getTemperature")
                        && m.methodType().equalsString(TEMPERATURE_DESC))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Biome.getTemperature" + TEMPERATURE_DESC + " is gone"));
    }

    @Test
    void onlyGetTemperatureReadsTheCache() {
        Set<String> readers = new TreeSet<>();
        Set<String> writers = new TreeSet<>();
        List<ClassModel> nest = biomeNest();
        assertTrue(nest.size() > 1, "Biome has no nest members any more");
        for (ClassModel model : nest) {
            String owner = model.thisClass().asInternalName();
            for (MethodModel method : model.methods()) {
                String where = owner + "." + method.methodName().stringValue();
                method.code().ifPresent(code -> code.forEach(element -> {
                    if (element instanceof FieldInstruction field
                            && field.owner().asInternalName().equals(BIOME)
                            && field.name().equalsString("temperatureCache")) {
                        (field.opcode() == Opcode.PUTFIELD ? writers : readers).add(where);
                    }
                }));
            }
        }
        assertEquals(Set.of(BIOME + ".getTemperature"), readers);
        assertEquals(Set.of(BIOME + ".<init>"), writers);
    }

    @Test
    void getTemperatureOnlyCachesTheHeightAdjustedTemperature() {
        Set<String> used = new TreeSet<>();
        List<Instruction> code = getTemperature().code().orElseThrow().elementList().stream()
                .filter(Instruction.class::isInstance).map(Instruction.class::cast).toList();
        int computeAt = -1;
        for (int i = 0; i < code.size(); i++) {
            if (code.get(i) instanceof InvokeInstruction invoke) {
                String target = invoke.owner().asInternalName() + "." + invoke.name().stringValue()
                        + invoke.type().stringValue();
                used.add(target);
                if (target.equals(BIOME + ".getHeightAdjustedTemperature" + TEMPERATURE_DESC)) {
                    computeAt = i;
                }
            } else if (code.get(i) instanceof FieldInstruction field) {
                used.add(field.opcode() + " " + field.owner().asInternalName() + "." + field.name().stringValue());
            }
        }
        assertEquals(
                Set.of(
                        BLOCK_POS + ".asLong()J",
                        "GETFIELD " + BIOME + ".temperatureCache",
                        "java/lang/ThreadLocal.get()Ljava/lang/Object;",
                        MAP + ".get(J)F",
                        "java/lang/Float.isNaN(F)Z",
                        BIOME + ".getHeightAdjustedTemperature" + TEMPERATURE_DESC,
                        MAP + ".size()I",
                        MAP + ".removeFirstFloat()F",
                        MAP + ".put(JF)F"
                ),
                used
        );
        List<Integer> loadedSlots = new ArrayList<>();
        for (int i = computeAt - 3; i < computeAt; i++) {
            assertInstanceOf(LoadInstruction.class, code.get(i), "argument " + (i - computeAt + 3));
            loadedSlots.add(((LoadInstruction) code.get(i)).slot());
        }
        assertEquals(List.of(0, 1, 2), loadedSlots);
    }
}
