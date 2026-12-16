package ferritealloy.mixin.nativepurge;

import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteMixinConfig;

public class Config extends FerriteMixinConfig {
    public Config() {
        super(FerriteConfig.PURGE_NATIVE_MEMORY_AFTER_LOAD, LithiumSupportState.NO_CONFLICT, true);
    }
}
