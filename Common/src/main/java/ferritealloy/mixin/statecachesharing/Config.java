package ferritealloy.mixin.statecachesharing;

import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteMixinConfig;

public class Config extends FerriteMixinConfig {
    public Config() {
        super(FerriteConfig.SHARE_BLOCKSTATE_CACHES, LithiumSupportState.NO_CONFLICT, true);
    }
}
