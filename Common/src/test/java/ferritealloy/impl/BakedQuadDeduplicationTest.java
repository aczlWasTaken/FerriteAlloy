package ferritealloy.impl;

import com.google.common.collect.Interner;
import com.google.common.collect.Interners;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class BakedQuadDeduplicationTest {
    private static final Vector3fc A = new Vector3f(0, 0, 0);
    private static final Vector3fc B = new Vector3f(0, 1, 0);
    private static final Vector3fc C = new Vector3f(1, 1, 0);
    private static final Vector3fc D = new Vector3f(1, 0, 0);

    private static BakedQuad.MaterialInfo material(int tint, boolean shade) {
        return new BakedQuad.MaterialInfo(null, ChunkSectionLayer.SOLID, null, null, null, tint,
                shade ? null : Direction.UP, 0);
    }

    private static BakedQuad quad(Vector3fc p0, long uv0, Direction direction, BakedQuad.MaterialInfo material) {
        return new BakedQuad(p0, B, C, D, uv0, 2L, 3L, 4L, direction, material);
    }

    @Test
    public void equalQuadsAreShared() {
        Interner<BakedQuad> interner = Interners.newStrongInterner();
        BakedQuad first = quad(A, 1L, Direction.UP, material(-1, true));
        BakedQuad second = quad(new Vector3f(0, 0, 0), 1L, Direction.UP, material(-1, true));
        assertNotSame(first, second);
        assertSame(first, interner.intern(first));
        assertSame(first, interner.intern(second));
    }

    @Test
    public void anyDifferenceKeepsQuadsApart() {
        Interner<BakedQuad> interner = Interners.newStrongInterner();
        BakedQuad base = interner.intern(quad(A, 1L, Direction.UP, material(-1, true)));
        BakedQuad[] variants = {
                quad(new Vector3f(0, 0, 0.001f), 1L, Direction.UP, material(-1, true)),
                quad(A, 5L, Direction.UP, material(-1, true)),
                quad(A, 1L, Direction.DOWN, material(-1, true)),
                quad(A, 1L, Direction.UP, material(0, true)),
                quad(A, 1L, Direction.UP, material(-1, false)),
        };
        for (BakedQuad variant : variants) {
            assertSame(variant, interner.intern(variant), variant::toString);
            assertNotSame(base, interner.intern(variant));
        }
    }

    @Test
    public void countersStartAtZeroAndCount() {
        long hits = BakedQuadDeduplication.hits();
        long misses = BakedQuadDeduplication.misses();
        BakedQuadDeduplication.record(true);
        BakedQuadDeduplication.record(false);
        BakedQuadDeduplication.record(false);
        assertEquals(hits + 1, BakedQuadDeduplication.hits());
        assertEquals(misses + 2, BakedQuadDeduplication.misses());
    }
}
