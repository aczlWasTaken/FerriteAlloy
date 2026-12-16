package ferritealloy.impl;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.ArrayVoxelShape;
import net.minecraft.world.phys.shapes.CubeVoxelShape;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.LongAdder;

public final class OcclusionFaces {
    private static final Logger LOGGER = LoggerFactory.getLogger("ferritealloy");
    private static final int FACE_COUNT = Direction.values().length;
    private static final VarHandle SHAPE_FACES;

    static {
        try {
            SHAPE_FACES = MethodHandles.privateLookupIn(VoxelShape.class, MethodHandles.lookup())
                    .findVarHandle(VoxelShape.class, "faces", VoxelShape[].class);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException("Could not access VoxelShape.faces", e);
        }
    }

    private static final Map<ShapeKey, VoxelShape[]> CANONICAL = new HashMap<>();
    private static final LongAdder SHARED = new LongAdder();
    private static final LongAdder SKIPPED = new LongAdder();
    private static final LongAdder MISMATCHED = new LongAdder();
    private static volatile boolean loggedMismatch;

    private OcclusionFaces() {
    }

    public static VoxelShape[] share(VoxelShape occlusion, VoxelShape[] byFace) {
        if (occlusion == null || byFace == null || byFace.length != FACE_COUNT || !isShareable(occlusion)) {
            SKIPPED.increment();
            return byFace;
        }
        for (VoxelShape face : byFace) {
            if (face == null) {
                SKIPPED.increment();
                return byFace;
            }
        }
        VoxelShape[] canonical;
        synchronized (CANONICAL) {
            canonical = CANONICAL.putIfAbsent(new ShapeKey(occlusion), byFace);
        }
        if (canonical == null) {
            canonical = byFace;
        } else if (canonical != byFace) {
            for (int i = 0; i < FACE_COUNT; i++) {
                if (!sameContent(canonical[i], byFace[i])) {
                    MISMATCHED.increment();
                    if (!loggedMismatch) {
                        loggedMismatch = true;
                        LOGGER.warn(
                                "FerriteAlloy: occlusion faces of equal shapes differ ({} vs {}), keeping them unshared",
                                canonical[i], byFace[i]
                        );
                    }
                    return byFace;
                }
            }
        }
        SHAPE_FACES.set(occlusion, canonical);
        SHARED.increment();
        return canonical;
    }

    static boolean isShareable(VoxelShape shape) {
        Class<?> type = shape.getClass();
        return type == ArrayVoxelShape.class || type == CubeVoxelShape.class;
    }

    static boolean sameContent(VoxelShape a, VoxelShape b) {
        if (a == b) {
            return true;
        }
        if (a == null || b == null || a.getClass() != b.getClass()) {
            return false;
        }
        for (Direction.Axis axis : Direction.Axis.VALUES) {
            if (!a.getCoords(axis).equals(b.getCoords(axis))) {
                return false;
            }
        }
        return a.toAabbs().equals(b.toAabbs());
    }

    public static long shared() {
        return SHARED.sum();
    }

    public static long skipped() {
        return SKIPPED.sum();
    }

    public static long mismatched() {
        return MISMATCHED.sum();
    }

    public static int canonicalShapes() {
        synchronized (CANONICAL) {
            return CANONICAL.size();
        }
    }

    private static final class ShapeKey {
        private final VoxelShape shape;
        private final int hash;

        ShapeKey(VoxelShape shape) {
            this.shape = shape;
            int h = shape.getClass().hashCode();
            for (Direction.Axis axis : Direction.Axis.VALUES) {
                h = 31 * h + shape.getCoords(axis).hashCode();
            }
            this.hash = h;
        }

        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public boolean equals(Object obj) {
            return obj instanceof ShapeKey other && hash == other.hash && sameContent(shape, other.shape);
        }
    }
}
