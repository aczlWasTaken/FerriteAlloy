package ferritealloy.mixin.memoryreserve;

import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteMixinConfig;

public class Config extends FerriteMixinConfig {
    public Config() {
        super(FerriteConfig.REMOVE_MEMORY_RESERVE, LithiumSupportState.NO_CONFLICT, true);
    }
}
