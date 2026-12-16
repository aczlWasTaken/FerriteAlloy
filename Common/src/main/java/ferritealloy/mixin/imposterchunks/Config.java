package ferritealloy.mixin.imposterchunks;

import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteMixinConfig;

public class Config extends FerriteMixinConfig {
    public Config() {
        super(FerriteConfig.COMPACT_IMPOSTER_CHUNKS, LithiumSupportState.NO_CONFLICT, false);
    }
}
