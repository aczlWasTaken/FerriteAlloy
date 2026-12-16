package ferritealloy.impl;

import ferritealloy.gui.OptionCatalog;
import ferritealloy.mixin.config.FerriteConfig;
import net.minecraft.util.MemoryReserve;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

class MemoryReserveTest {
    private static byte[] reserve() throws ReflectiveOperationException {
        Field field = MemoryReserve.class.getDeclaredField("reserve");
        field.setAccessible(true);
        return (byte[]) field.get(null);
    }

    @Test
    void releasingWithoutAReserveDoesNothingAndDoesNotThrow() throws ReflectiveOperationException {
        MemoryReserve.release();
        assertNull(reserve());
        MemoryReserve.release();
        assertNull(reserve());
    }

    @Test
    void vanillaAllocatesTenMebibytesAndReleaseFreesIt() throws ReflectiveOperationException {
        MemoryReserve.allocate();
        try {
            assertEquals(10 * 1024 * 1024, reserve().length);
        } finally {
            MemoryReserve.release();
        }
        assertNull(reserve());
    }

    @Test
    void optionIsDangerousAndOffByDefault() {
        FerriteConfig.Option option = FerriteConfig.REMOVE_MEMORY_RESERVE;
        assertFalse(option.getDefaultValue());
        assertTrue(option.getDependencies().isEmpty());
        OptionCatalog.Entry entry = OptionCatalog.get(option);
        assertEquals(OptionCatalog.Tier.DANGEROUS, entry.tier());
        assertTrue(entry.tier().needsWarning());
    }

    @Test
    void riskTextSaysWhatCanGoWrong() {
        String risk = OptionCatalog.get(FerriteConfig.REMOVE_MEMORY_RESERVE).risk().toLowerCase(Locale.ROOT);
        assertTrue(risk.contains("out-of-memory screen"), risk);
        assertTrue(risk.contains("without saving"), risk);
        assertTrue(risk.contains("corrupt"), risk);
        assertTrue(risk.contains("10 mb"), risk);
    }

    @Test
    void optionComesLastInTheConfig() {
        var all = FerriteConfig.all();
        assertSame(FerriteConfig.REMOVE_MEMORY_RESERVE, all.get(all.size() - 1));
    }
}
