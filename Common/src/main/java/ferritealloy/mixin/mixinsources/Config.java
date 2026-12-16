package ferritealloy.mixin.mixinsources;

import ferritealloy.impl.MixinSourceRelease;
import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteMixinConfig;

public class Config extends FerriteMixinConfig {
    public Config() {
        super(FerriteConfig.RELEASE_MIXIN_SOURCES, LithiumSupportState.NO_CONFLICT, true);
    }

    @Override
    public void onLoad(String mixinPackage) {
        super.onLoad(mixinPackage);
        if (FerriteConfig.RELEASE_MIXIN_SOURCES.isEnabled()) {
            MixinSourceRelease.register();
        }
    }
}
