package ferritealloy.mixin.pendingtickprobes;

import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteMixinConfig;

public class Config extends FerriteMixinConfig {
    public Config() {
        super(FerriteConfig.COMPACT_PENDING_TICKS, LithiumSupportState.INCOMPATIBLE, true);
    }
}
