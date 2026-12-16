package ferritealloy.mixin.sharedstrings;

import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteMixinConfig;

public class Config extends FerriteMixinConfig {
    public Config() {
        super(FerriteConfig.INTERN_REPEATED_STRINGS, LithiumSupportState.NO_CONFLICT, true);
    }
}
