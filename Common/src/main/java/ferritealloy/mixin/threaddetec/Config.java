package ferritealloy.mixin.threaddetec;

import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteMixinConfig;

public class Config extends FerriteMixinConfig {
    public Config() {
        super(FerriteConfig.THREADING_DETECTOR, LithiumSupportState.INCOMPATIBLE, false);
    }
}
