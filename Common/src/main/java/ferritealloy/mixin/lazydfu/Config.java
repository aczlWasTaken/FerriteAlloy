package ferritealloy.mixin.lazydfu;

import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteMixinConfig;

public class Config extends FerriteMixinConfig {
    public Config() {
        super(FerriteConfig.LAZY_DATA_FIXER_TYPES);
    }
}
