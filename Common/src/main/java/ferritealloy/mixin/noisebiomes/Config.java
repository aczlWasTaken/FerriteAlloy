package ferritealloy.mixin.noisebiomes;

import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteMixinConfig;

public class Config extends FerriteMixinConfig {
    public Config() {
        super(FerriteConfig.DROP_NOISE_CHUNKS_AFTER_BIOMES, LithiumSupportState.NO_CONFLICT, true);
    }
}
