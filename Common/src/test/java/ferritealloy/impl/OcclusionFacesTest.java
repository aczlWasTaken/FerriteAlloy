package ferritealloy.impl;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.ArrayVoxelShape;
import net.minecraft.world.phys.shapes.CubeVoxelShape;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.SliceShape;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

public class OcclusionFacesTest {
    private static final Direction[] DIRECTIONS = Direction.values();

    private static VoxelShape[] vanillaByFace(VoxelShape occlusion) {
        VoxelShape[] byFace = new VoxelShape[DIRECTIONS.length];
        for (Direction direction : DIRECTIONS) {
            byFace[direction.ordinal()] = occlusion.getFaceShape(direction);
        }
        return byFace;
    }

    private static VoxelShape stairs(double height) {
        return Shapes.or(
                Shapes.box(0, 0, 0, 1, height, 1),
                Shapes.box(0, height, 0.5, 1, 1, 1)
        );
    }

    private static void assertMatchesVanilla(Supplier<VoxelShape> factory, VoxelShape[] shared) {
        VoxelShape[] fresh = vanillaByFace(factory.get());
        for (int i = 0; i < fresh.length; i++) {
            assertTrue(OcclusionFaces.sameContent(fresh[i], shared[i]), "face " + DIRECTIONS[i]);
            if (fresh[i] == Shapes.empty() || fresh[i] == Shapes.block()) {
                assertSame(fresh[i], shared[i], "face " + DIRECTIONS[i]);
            }
        }
    }

    @Test
    public void equalShapesShareOneFaceArray() {
        Supplier<VoxelShape> factory = () -> stairs(0.311);
        VoxelShape first = factory.get();
        VoxelShape second = factory.get();
        assertNotSame(first, second);
        assertInstanceOf(ArrayVoxelShape.class, first);

        VoxelShape[] firstByFace = vanillaByFace(first);
        VoxelShape[] canonical = OcclusionFaces.share(first, firstByFace);
        assertSame(firstByFace, canonical);

        VoxelShape[] secondByFace = vanillaByFace(second);
        assertNotSame(canonical, secondByFace);
        assertSame(canonical, OcclusionFaces.share(second, secondByFace));

        for (Direction direction : DIRECTIONS) {
            assertSame(canonical[direction.ordinal()], first.getFaceShape(direction));
            assertSame(canonical[direction.ordinal()], second.getFaceShape(direction));
        }
        assertMatchesVanilla(factory, canonical);
        assertSame(canonical, OcclusionFaces.share(second, vanillaByFace(second)));
        assertTrue(OcclusionFaces.shared() >= 3);
    }

    @Test
    public void sharedFacesMatchVanillaForSeveralShapes() {
        List<Supplier<VoxelShape>> factories = List.of(
                () -> Shapes.box(0, 0, 0, 1, 0.5, 1),
                () -> Shapes.box(0.25, 0, 0.25, 0.75, 0.877, 0.75),
                () -> stairs(0.613),
                () -> Shapes.or(Shapes.box(0, 0, 0, 0.3, 0.9, 1), Shapes.box(0.7, 0, 0, 1, 0.9, 1)),
                () -> Shapes.box(0, 0.1, 0, 1, 0.633, 1)
        );
        for (Supplier<VoxelShape> factory : factories) {
            VoxelShape a = factory.get();
            VoxelShape b = factory.get();
            VoxelShape[] canonical = OcclusionFaces.share(a, vanillaByFace(a));
            assertSame(canonical, OcclusionFaces.share(b, vanillaByFace(b)));
            assertMatchesVanilla(factory, canonical);
        }
        assertInstanceOf(CubeVoxelShape.class, factories.get(0).get());
    }

    @Test
    public void differentShapesAreNotShared() {
        VoxelShape low = stairs(0.257);
        VoxelShape high = stairs(0.258);
        VoxelShape[] lowFaces = OcclusionFaces.share(low, vanillaByFace(low));
        VoxelShape[] highFaces = OcclusionFaces.share(high, vanillaByFace(high));
        assertNotSame(lowFaces, highFaces);
        assertFalse(OcclusionFaces.sameContent(low, high));
        assertFalse(OcclusionFaces.sameContent(lowFaces[Direction.NORTH.ordinal()], highFaces[Direction.NORTH.ordinal()]));
    }

    @Test
    public void incompleteArraysAndOtherShapeClassesAreSkipped() {
        long skippedBefore = OcclusionFaces.skipped();
        VoxelShape shape = stairs(0.441);
        VoxelShape[] incomplete = vanillaByFace(shape);
        incomplete[Direction.EAST.ordinal()] = null;
        assertSame(incomplete, OcclusionFaces.share(shape, incomplete));

        VoxelShape slice = stairs(0.442).getFaceShape(Direction.NORTH);
        assertInstanceOf(SliceShape.class, slice);
        VoxelShape[] sliceFaces = vanillaByFace(slice);
        assertSame(sliceFaces, OcclusionFaces.share(slice, sliceFaces));

        assertSame(null, OcclusionFaces.share(shape, null));
        assertEquals(skippedBefore + 3, OcclusionFaces.skipped());

        VoxelShape equal = stairs(0.441);
        VoxelShape[] equalFaces = vanillaByFace(equal);
        assertSame(equalFaces, OcclusionFaces.share(equal, equalFaces));
    }

    @Test
    public void differingFacesKeepTheVanillaArray() {
        VoxelShape first = stairs(0.719);
        VoxelShape[] canonical = OcclusionFaces.share(first, vanillaByFace(first));

        VoxelShape second = stairs(0.719);
        VoxelShape[] wrong = vanillaByFace(second);
        VoxelShape ownNorth = wrong[Direction.NORTH.ordinal()];
        wrong[Direction.NORTH.ordinal()] = Shapes.block();
        long mismatchedBefore = OcclusionFaces.mismatched();
        assertSame(wrong, OcclusionFaces.share(second, wrong));
        assertEquals(mismatchedBefore + 1, OcclusionFaces.mismatched());
        assertSame(ownNorth, second.getFaceShape(Direction.NORTH));
        assertNotSame(canonical[Direction.NORTH.ordinal()], second.getFaceShape(Direction.NORTH));
    }

    @Test
    public void concurrentStatesAgreeOnOneCanonicalArray() throws Exception {
        int threads = 4;
        int perThread = 200;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<List<VoxelShape[]>>> futures = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    List<VoxelShape[]> results = new ArrayList<>();
                    for (int i = 0; i < perThread; i++) {
                        VoxelShape shape = stairs(0.0625 * (1 + i % 8) + 0.001);
                        results.add(OcclusionFaces.share(shape, vanillaByFace(shape)));
                    }
                    return results;
                }));
            }
            start.countDown();
            List<List<VoxelShape[]>> all = new ArrayList<>();
            for (Future<List<VoxelShape[]>> future : futures) {
                all.add(future.get());
            }
            for (int i = 0; i < perThread; i++) {
                VoxelShape[] expected = all.get(0).get(i % 8);
                for (List<VoxelShape[]> results : all) {
                    assertSame(expected, results.get(i));
                }
            }
        } finally {
            pool.shutdownNow();
        }
    }
}
