package ferritealloy.impl;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.lighting.BlockLightSectionStorage;
import net.minecraft.world.level.lighting.DataLayerStorageMap;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

public class UpdatedLightCollapseTest {
    private static byte[] filled(int value) {
        byte[] data = new byte[UniformLightLayers.LAYER_BYTES];
        Arrays.fill(data, (byte) (value | (value << 4)));
        return data;
    }

    private static DataLayerStorageMap<?> map(long[] keys, DataLayer[] layers) {
        var backing = new Long2ObjectOpenHashMap<DataLayer>();
        for (int i = 0; i < keys.length; i++) {
            backing.put(keys[i], layers[i]);
        }
        try {
            Class<?> type = Class.forName(BlockLightSectionStorage.class.getName() + "$BlockDataLayerStorageMap");
            Constructor<?> constructor = type.getDeclaredConstructor(Long2ObjectOpenHashMap.class);
            constructor.setAccessible(true);
            return (DataLayerStorageMap<?>) constructor.newInstance(backing);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    public void replacesUniformChangedLayersWithoutTouchingTheOldObject() {
        DataLayer full = new DataLayer(filled(15));
        var map = map(new long[]{1}, new DataLayer[]{full});
        UpdatedLightCollapse.collapseChanged(LongSet.of(1), map);

        DataLayer replaced = map.getLayer(1);
        assertNotSame(full, replaced);
        assertTrue(replaced.isDefinitelyFilledWith(15));
        assertFalse(full.isDefinitelyHomogenous());
        assertArrayEquals(filled(15), full.getData());
        for (int i = 0; i < 16; i++) {
            assertEquals(full.get(i, 15 - i, i / 2), replaced.get(i, 15 - i, i / 2));
        }
    }

    @Test
    public void leavesOtherLayersAlone() {
        byte[] mixed = filled(15);
        mixed[700] = 0x7F;
        DataLayer nonUniform = new DataLayer(mixed);
        DataLayer zero = new DataLayer(filled(0));
        DataLayer arrayLess = new DataLayer(15);
        DataLayer unchanged = new DataLayer(filled(15));
        var map = map(new long[]{1, 2, 3, 4}, new DataLayer[]{nonUniform, zero, arrayLess, unchanged});

        UpdatedLightCollapse.collapseChanged(LongSet.of(1, 2, 3, 5), map);

        assertSame(nonUniform, map.getLayer(1));
        assertSame(zero, map.getLayer(2), "isEmpty() decides saving/sending, zero layers must keep their array");
        assertSame(arrayLess, map.getLayer(3));
        assertTrue(arrayLess.isDefinitelyHomogenous(), "must not call getData() on array-less layers (allocates)");
        assertSame(unchanged, map.getLayer(4), "sections not changed in this batch are already published");
        assertNull(map.getLayer(5));
    }

    @Test
    public void clearsTheLookupCache() {
        DataLayer full = new DataLayer(filled(9));
        var map = map(new long[]{42}, new DataLayer[]{full});
        assertSame(full, map.getLayer(42));
        UpdatedLightCollapse.collapseChanged(new LongOpenHashSet(new long[]{42}), map);
        assertNotSame(full, map.getLayer(42));
        assertTrue(map.getLayer(42).isDefinitelyFilledWith(9));
    }

    @Test
    public void nextWriteCopiesAndRecreatesTheArray() {
        var map = map(new long[]{7}, new DataLayer[]{new DataLayer(filled(15))});
        UpdatedLightCollapse.collapseChanged(LongSet.of(7), map);
        DataLayer published = map.getLayer(7);
        DataLayer toWrite = map.copyDataLayer(7);
        toWrite.set(1, 2, 3, 4);

        byte[] expected = filled(15);
        DataLayer reference = new DataLayer(expected);
        reference.set(1, 2, 3, 4);
        assertArrayEquals(reference.getData(), toWrite.getData());
        assertTrue(published.isDefinitelyFilledWith(15), "the published layer must not see the write");
    }
}
