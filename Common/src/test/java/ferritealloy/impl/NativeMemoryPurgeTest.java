package ferritealloy.impl;

import org.junit.jupiter.api.Test;
import org.lwjgl.system.MemoryUtil;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

public class NativeMemoryPurgeTest {
    @Test
    void purgesAfterFreeing() {
        assumeTrue(NativeMemoryPurge.available(), "LWJGL does not allocate with jemalloc in this environment");
        long[] blocks = new long[10_000];
        for (int i = 0; i < blocks.length; i++) {
            blocks[i] = MemoryUtil.nmemAlloc(1024);
            assertNotEquals(0, blocks[i]);
        }
        for (long block : blocks) {
            MemoryUtil.nmemFree(block);
        }
        long before = NativeMemoryPurge.purges();
        assertTrue(NativeMemoryPurge.purge());
        assertEquals(before + 1, NativeMemoryPurge.purges());
        long again = MemoryUtil.nmemAlloc(1 << 20);
        assertNotEquals(0, again);
        MemoryUtil.memSet(again, 1, 1 << 20);
        MemoryUtil.nmemFree(again);
    }
}
