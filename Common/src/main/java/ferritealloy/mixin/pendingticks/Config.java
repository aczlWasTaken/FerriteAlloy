package ferritealloy.mixin.pendingticks;

import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteMixinConfig;

public class Config extends FerriteMixinConfig {
    public Config() {
        super(FerriteConfig.COMPACT_PENDING_TICKS, LithiumSupportState.NO_CONFLICT, true);
    }
}
