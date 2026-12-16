package ferritealloy.mixin.templatenbt;

import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteMixinConfig;

public class Config extends FerriteMixinConfig {
    public Config() {
        super(FerriteConfig.INTERN_STRUCTURE_TEMPLATE_NBT, LithiumSupportState.NO_CONFLICT, true);
    }
}
