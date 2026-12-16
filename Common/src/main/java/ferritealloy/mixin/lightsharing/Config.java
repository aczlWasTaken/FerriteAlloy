package ferritealloy.mixin.lightsharing;

import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteMixinConfig;

public class Config extends FerriteMixinConfig {
    public Config() {
        super(FerriteConfig.SHARE_SINGLEPLAYER_LIGHT);
    }
}
