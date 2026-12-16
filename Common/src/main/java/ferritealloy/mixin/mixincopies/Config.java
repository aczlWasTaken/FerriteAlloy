package ferritealloy.mixin.mixincopies;

import ferritealloy.impl.MixinCopyRelease;
import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteMixinConfig;

public class Config extends FerriteMixinConfig {
    public Config() {
        super(FerriteConfig.RELEASE_MIXIN_COPIES);
    }

    @Override
    public void onLoad(String mixinPackage) {
        super.onLoad(mixinPackage);
        if (FerriteConfig.RELEASE_MIXIN_COPIES.isEnabled()) {
            MixinCopyRelease.register();
        } else {
            LOGGER.warn("releaseMixinCopies is disabled by config");
        }
    }
}
