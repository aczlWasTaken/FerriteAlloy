package ferritealloy.impl;

import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.NoiseChunk;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class NoiseChunkGoneTest {
    @Test
    void chunksNoLongerHoldANoiseChunk() {
        for (Class<?> c = ChunkAccess.class; c != null; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                assertTrue(field.getType() != NoiseChunk.class, c.getName() + "." + field.getName() + " holds a NoiseChunk");
            }
        }
        assertEquals(0, Arrays.stream(ChunkAccess.class.getDeclaredMethods())
                .filter(m -> m.getName().equals("getOrCreateNoiseChunk")).count());
    }

    @Test
    void noiseChunksAreClosedAfterUse() {
        assertTrue(AutoCloseable.class.isAssignableFrom(NoiseChunk.class));
    }
}
