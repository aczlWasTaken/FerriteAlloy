package ferritealloy.mixin.codeccompressors;

import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteMixinConfig;

public class Config extends FerriteMixinConfig {
    public Config() {
        super(FerriteConfig.LAZY_CODEC_COMPRESSORS);
    }
}
