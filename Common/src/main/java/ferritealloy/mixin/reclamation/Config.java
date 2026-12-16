package ferritealloy.mixin.reclamation;

import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteMixinConfig;

public class Config extends FerriteMixinConfig {
    public Config() {
        super(FerriteConfig.AGGRESSIVE_MEMORY_RECLAMATION, LithiumSupportState.NO_CONFLICT, true);
    }
}
