package ferritealloy.mixin.dfucaches;

import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteMixinConfig;

public class Config extends FerriteMixinConfig {
    public Config() {
        super(FerriteConfig.CLEAR_IDLE_DATA_FIXER_CACHES);
    }
}
