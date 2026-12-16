package ferritealloy.impl;

import net.minecraft.world.level.chunk.DataLayer;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

public class UniformLightLayersTest {
    private static byte[] filled(int value) {
        byte[] data = new byte[UniformLightLayers.LAYER_BYTES];
        Arrays.fill(data, (byte) (value | (value << 4)));
        return data;
    }

    @Test
    public void detectsEveryNonZeroUniformValue() {
        for (int value = 1; value <= 15; value++) {
            assertEquals(value, UniformLightLayers.uniformNonZeroValue(filled(value)), "value " + value);
        }
    }

    @Test
    public void leavesZeroLayersAlone() {
        assertEquals(-1, UniformLightLayers.uniformNonZeroValue(filled(0)));
    }

    @Test
    public void rejectsASingleDifferentNibbleAnywhere() {
        for (int value = 1; value <= 15; value++) {
            for (int index = 0; index < 4096; index++) {
                byte[] data = filled(value);
                int other = value == 15 ? 14 : value + 1;
                int shift = 4 * (index & 1);
                data[index >> 1] = (byte) ((data[index >> 1] & ~(0xF << shift)) | (other << shift));
                assertEquals(-1, UniformLightLayers.uniformNonZeroValue(data), "value " + value + ", nibble " + index);
            }
        }
    }

    @Test
    public void rejectsOtherSizesAndRandomData() {
        assertEquals(-1, UniformLightLayers.uniformNonZeroValue(new byte[0]));
        assertEquals(-1, UniformLightLayers.uniformNonZeroValue(Arrays.copyOf(filled(15), 1024)));
        Random random = new Random(42);
        for (int i = 0; i < 100; i++) {
            byte[] data = new byte[UniformLightLayers.LAYER_BYTES];
            random.nextBytes(data);
            assertEquals(-1, UniformLightLayers.uniformNonZeroValue(data));
        }
    }

    @Test
    public void arrayLessFormMatchesVanillaArrayForm() {
        for (int value = 1; value <= 15; value++) {
            DataLayer withArray = new DataLayer(filled(value));
            DataLayer arrayLess = new DataLayer(value);
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        assertEquals(withArray.get(x, y, z), arrayLess.get(x, y, z));
                    }
                }
            }
            assertFalse(arrayLess.isEmpty());
            assertEquals(withArray.isEmpty(), arrayLess.isEmpty());
            assertArrayEquals(withArray.copy().getData(), arrayLess.copy().getData());

            DataLayer written = arrayLess.copy();
            written.set(3, 7, 11, value == 1 ? 2 : 1);
            withArray.set(3, 7, 11, value == 1 ? 2 : 1);
            assertArrayEquals(withArray.getData(), written.getData());
            assertEquals(value, arrayLess.get(3, 7, 11), "the source of a copy must not change");
        }
    }
}
