package ferritealloy.mixin.chunkcollections;

import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteMixinConfig;

public class Config extends FerriteMixinConfig {
    public Config() {
        super(FerriteConfig.COMPACT_EMPTY_CHUNK_COLLECTIONS, LithiumSupportState.NO_CONFLICT, false);
    }
}
