package ferritealloy.mixin.noisechunk;

import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteMixinConfig;

public class Config extends FerriteMixinConfig {
    public Config() {
        super(FerriteConfig.DROP_FINISHED_NOISE_CHUNKS, LithiumSupportState.NO_CONFLICT, true);
    }
}
