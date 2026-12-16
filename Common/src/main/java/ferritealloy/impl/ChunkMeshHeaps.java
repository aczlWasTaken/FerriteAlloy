package ferritealloy.impl;

public final class ChunkMeshHeaps {
    private static final int MIB = 1024 * 1024;

    public static final int USAGE_INDEX = 64;

    public static final int VANILLA_VERTEX_HEAP = 128 * MIB;
    public static final int VANILLA_INDEX_HEAP = 32 * MIB;
    public static final int VERTEX_STAGING = 32 * MIB;
    public static final int INDEX_STAGING = 2 * MIB;

    public static final int VERTEX_HEAP = 36 * MIB;
    public static final int INDEX_HEAP = 8 * MIB;

    private ChunkMeshHeaps() {
    }

    public static int heapSize(int usage, int vanillaHeapSize, int stagingBufferSize) {
        boolean index = (usage & USAGE_INDEX) != 0;
        int size = index ? INDEX_HEAP : VERTEX_HEAP;
        int maxStaging = index ? INDEX_STAGING : VERTEX_STAGING;
        if (stagingBufferSize > maxStaging || size >= vanillaHeapSize) {
            return vanillaHeapSize;
        }
        return size;
    }
}
