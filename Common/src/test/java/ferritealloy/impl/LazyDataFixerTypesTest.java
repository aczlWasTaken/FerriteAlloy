package ferritealloy.impl;

import com.mojang.datafixers.DataFixUtils;
import com.mojang.datafixers.DataFixer;
import com.mojang.datafixers.schemas.Schema;
import com.mojang.datafixers.types.Type;
import com.mojang.serialization.Dynamic;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.*;

public class LazyDataFixerTypesTest {
    private static DataFixer fixer;

    @BeforeAll
    public static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        fixer = DataFixers.getDataFixer();
    }

    @SuppressWarnings("unchecked")
    private static Map<Integer, Schema> schemas() throws ReflectiveOperationException {
        Field field = fixer.getClass().getDeclaredField("schemas");
        field.setAccessible(true);
        return (Map<Integer, Schema>) field.get(fixer);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Type<?>> rebuild(Schema schema) throws ReflectiveOperationException {
        Method buildTypes = Schema.class.getDeclaredMethod("buildTypes");
        buildTypes.setAccessible(true);
        return (Map<String, Type<?>>) buildTypes.invoke(schema);
    }

    @Test
    public void rebuildingEverySchemaGivesTheSameTypes() throws ReflectiveOperationException {
        Map<Integer, Schema> schemas = schemas();
        assertTrue(schemas.size() > 100, "expected the full vanilla schema list, got " + schemas.size());
        for (Schema schema : schemas.values()) {
            Set<String> names = new TreeSet<>(schema.types());
            Map<String, Type<?>> rebuilt = rebuild(schema);
            assertEquals(names, new TreeSet<>(rebuilt.keySet()), "type names of schema " + schema.getVersionKey());
            for (String name : names) {
                Type<?> eager = schema.getTypeRaw(() -> name);
                Type<?> later = rebuilt.get(name);
                assertEquals(eager.toString(), later.toString(), "type " + name + " of schema " + schema.getVersionKey());
                assertEquals(eager, later, "type " + name + " of schema " + schema.getVersionKey());
            }
        }
    }

    @Test
    public void currentDataIsReturnedUntouched() {
        int current = SharedConstants.getCurrentVersion().dataVersion().version();
        CompoundTag tag = new CompoundTag();
        tag.putString("id", "minecraft:chest");
        Dynamic<?> input = new Dynamic<>(NbtOps.INSTANCE, tag);
        assertSame(input, fixer.update(References.BLOCK_ENTITY, input, current, current));
    }

    @Test
    public void oldDataIsStillUpgraded() {
        int current = SharedConstants.getCurrentVersion().dataVersion().version();
        CompoundTag tag = new CompoundTag();
        tag.putString("id", "Chest");
        Dynamic<?> upgraded = fixer.update(References.BLOCK_ENTITY, new Dynamic<>(NbtOps.INSTANCE, tag), 99, current);
        assertEquals("minecraft:chest", upgraded.get("id").asString(""));
        assertNotNull(fixer.getSchema(DataFixUtils.makeKey(current)).getType(References.BLOCK_ENTITY));
    }
}
