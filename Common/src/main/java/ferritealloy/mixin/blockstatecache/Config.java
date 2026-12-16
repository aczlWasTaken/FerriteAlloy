package ferritealloy.mixin.blockstatecache;

import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteMixinConfig;

public class Config extends FerriteMixinConfig {
    public Config() {
        super(FerriteConfig.DEDUP_BLOCKSTATE_CACHE);
    }
}
