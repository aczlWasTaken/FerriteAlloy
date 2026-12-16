package ferritealloy.mixin.bakedquad;

import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteMixinConfig;

public class Config extends FerriteMixinConfig {
    public Config() {
        super(FerriteConfig.BAKED_QUAD_DEDUP);
    }
}
