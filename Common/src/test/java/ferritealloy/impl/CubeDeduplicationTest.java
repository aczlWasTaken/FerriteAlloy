package ferritealloy.impl;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

public class CubeDeduplicationTest {
    private static CubeDeduplication.Key key(float originX, Set<Direction> faces) {
        return CubeDeduplication.key(0, 16, originX, 2, 3, 4, 5, 6, 0.5f, 0.5f, 0.5f, false, 64, 32, faces);
    }

    @Test
    public void identicalCubesShareGeometry() {
        ModelPart.Polygon[] first = new ModelPart.Polygon[6];
        ModelPart.Polygon[] second = new ModelPart.Polygon[6];
        float x = 1001.25f;
        assertSame(first, CubeDeduplication.deduplicate(key(x, EnumSet.allOf(Direction.class)), first));
        assertSame(first, CubeDeduplication.deduplicate(key(x, EnumSet.allOf(Direction.class)), second));
    }

    @Test
    public void differentCubesKeepTheirOwnGeometry() {
        ModelPart.Polygon[] a = new ModelPart.Polygon[6];
        ModelPart.Polygon[] b = new ModelPart.Polygon[6];
        ModelPart.Polygon[] c = new ModelPart.Polygon[5];
        assertSame(a, CubeDeduplication.deduplicate(key(2001, EnumSet.allOf(Direction.class)), a));
        assertSame(b, CubeDeduplication.deduplicate(key(2002, EnumSet.allOf(Direction.class)), b));
        Set<Direction> noUp = EnumSet.complementOf(EnumSet.of(Direction.UP));
        assertSame(c, CubeDeduplication.deduplicate(key(2001, noUp), c));
    }

    @Test
    public void keyIsNotAffectedByLaterChangesToTheFaceSet() {
        Set<Direction> faces = EnumSet.allOf(Direction.class);
        CubeDeduplication.Key k = key(3001, faces);
        faces.remove(Direction.UP);
        assertEquals(6, k.visibleFaces().size());
        assertEquals(key(3001, EnumSet.allOf(Direction.class)), k);
    }

    @Test
    public void negativeAndPositiveZeroAreDistinct() {
        assertNotEquals(key(0.0f, Set.of()), key(-0.0f, Set.of()));
    }
}
