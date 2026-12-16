package ferritealloy.mixin.config;

import ferritealloy.util.Constants;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FerriteCoreCompatTest {
    @Test
    void ignoresLegacyKeyFromFerriteAlloyItself() {
        assertTrue(FerriteCoreCompat.ignoresOverrideKey(Constants.LEGACY_DISABLED_OVERRIDES_KEY, "ferritealloy"));
    }

    @Test
    void honoursLegacyKeyFromOtherMods() {
        assertFalse(FerriteCoreCompat.ignoresOverrideKey(Constants.LEGACY_DISABLED_OVERRIDES_KEY, "somemod"));
    }

    @Test
    void honoursOwnKeyFromEveryMod() {
        assertFalse(FerriteCoreCompat.ignoresOverrideKey(Constants.DISABLED_OVERRIDES_KEY, "ferritealloy"));
        assertFalse(FerriteCoreCompat.ignoresOverrideKey(Constants.DISABLED_OVERRIDES_KEY, "somemod"));
    }
}
