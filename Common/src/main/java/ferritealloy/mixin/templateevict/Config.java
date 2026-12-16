package ferritealloy.mixin.templateevict;

import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteMixinConfig;

public class Config extends FerriteMixinConfig {
    public Config() {
        super(FerriteConfig.EVICT_IDLE_STRUCTURE_TEMPLATES, LithiumSupportState.NO_CONFLICT, true);
    }
}
