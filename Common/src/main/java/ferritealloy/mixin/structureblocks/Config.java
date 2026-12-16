package ferritealloy.mixin.structureblocks;

import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteMixinConfig;

public class Config extends FerriteMixinConfig {
    public Config() {
        super(FerriteConfig.SHARE_STRUCTURE_TEMPLATE_BLOCKS);
    }
}
