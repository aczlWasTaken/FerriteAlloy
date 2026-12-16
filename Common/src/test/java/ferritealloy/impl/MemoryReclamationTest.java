package ferritealloy.impl;

import ferritealloy.gui.OptionCatalog;
import ferritealloy.mixin.config.FerriteConfig;
import org.junit.jupiter.api.Test;

import static ferritealloy.impl.MemoryReclamation.*;
import static org.junit.jupiter.api.Assertions.*;

class MemoryReclamationTest {
    @Test void requiresOptIn() {
        var option = FerriteConfig.AGGRESSIVE_MEMORY_RECLAMATION;
        assertFalse(option.getDefaultValue());
        assertEquals(OptionCatalog.Tier.RISKY, OptionCatalog.get(option).tier());
        assertTrue(option.getDependencies().isEmpty());
        assertSame(FerriteConfig.REMOVE_MEMORY_RESERVE, FerriteConfig.all().getLast());
    }

    @Test void idleAndBursty() {
        assertEquals(2048*M, desired(2048*M, 4096*M, 450*M, 10*M));
        assertEquals(4096*M, desired(2048*M, 4096*M, 2500*M, 900*M));
        assertEquals(3072*M, desired(2048*M, 4096*M, 2048*M, 10*M));
        assertEquals(3072*M, desired(3072*M, 4096*M, 400*M, 80*M));
    }

    @Test void noOscillation() {
        assertEquals(3000*M, adjust(3000*M, 2900*M, 90));
        assertEquals(3000*M, adjust(3000*M, 2200*M, 29));
        assertEquals(2200*M, adjust(3000*M, 2200*M, 30));
        assertEquals(4000*M, adjust(3000*M, 4000*M, 1));
    }

    @Test void respectUserAndUnsupportedConfigurations() {
        assertTrue(supports("ZGC Major Cycles", true, false, 2048*M, 4096*M));
        assertTrue(supports("G1 Old Generation", true, false, 8*M, 4096*M));
        assertFalse(supports("ZGC Major Cycles", true, true, 2048*M, 4096*M));
        assertFalse(supports("G1 Old Generation", false, false, 8*M, 4096*M));
        assertFalse(supports("ZGC Major Cycles", true, false, 2048*M, 2048*M));
        assertFalse(supports("PS MarkSweep", true, false, 8*M, 4096*M));
    }

    @Test void coalesceAllocatorPurges() {
        assertFalse(shouldPurge(5, 200, 5*M));
        assertFalse(shouldPurge(20, 119, 5*M));
        assertFalse(shouldPurge(20, 200, 100*M));
        assertTrue(shouldPurge(20, 200, 5*M));
        assertFalse(shouldPurge(100, 200, 5*M));
    }

    @Test void quietReleasesOnly() {
        assertTrue(shouldCollect(true,false,14,200,30,20*M,3000*M,800*M,2048*M));
        assertFalse(shouldCollect(false,false,14,200,30,20*M,3000*M,800*M,8*M));
        assertTrue(shouldCollect(false,true,14,200,30,20*M,3000*M,800*M,8*M));
        assertFalse(shouldCollect(true,true,14,179,30,20*M,3000*M,800*M,2048*M));
        assertFalse(shouldCollect(true,true,14,200,10,20*M,3000*M,800*M,2048*M));
        assertFalse(shouldCollect(true,true,14,200,30,120*M,3000*M,800*M,2048*M));
        assertFalse(shouldCollect(true,true,14,200,30,20*M,2048*M,800*M,2048*M));
        assertFalse(shouldCollect(true,true,61,200,30,20*M,3000*M,800*M,2048*M));
    }
}
