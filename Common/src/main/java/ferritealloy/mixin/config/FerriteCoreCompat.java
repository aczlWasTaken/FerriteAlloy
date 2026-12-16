package ferritealloy.mixin.config;

import ferritealloy.util.Constants;

public final class FerriteCoreCompat {
    public static final String FERRITECORE_ID = "ferritecore";
    public static final String WARNING = "FerriteCore is installed alongside FerriteAlloy; FerriteAlloy has switched"
            + " FerriteCore's optimizations off. Installing both is not recommended: remove FerriteCore.";

    private FerriteCoreCompat() {
    }

    public static boolean ignoresOverrideKey(String key, String modId) {
        return Constants.LEGACY_DISABLED_OVERRIDES_KEY.equals(key) && Constants.MODID.equals(modId);
    }

    public static boolean isFerriteCoreLoaded() {
        return Constants.PLATFORM_HOOKS.isModLoaded(FERRITECORE_ID);
    }
}
