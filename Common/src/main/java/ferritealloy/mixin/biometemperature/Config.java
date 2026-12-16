package ferritealloy.mixin.biometemperature;

import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteMixinConfig;

public class Config extends FerriteMixinConfig {
    public Config() {
        super(FerriteConfig.REMOVE_BIOME_TEMPERATURE_CACHE, LithiumSupportState.INCOMPATIBLE, false);
    }
}
