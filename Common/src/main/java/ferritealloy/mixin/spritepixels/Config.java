package ferritealloy.mixin.spritepixels;

import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteMixinConfig;

public class Config extends FerriteMixinConfig {
    private static final String MORE_CULLING = "ca.fxco.moreculling.MoreCulling";
    private static final boolean HAS_MORE_CULLING = hasClass(MORE_CULLING);
    private static boolean loggedMoreCulling;

    public Config() {
        super(FerriteConfig.RELEASE_SPRITE_PIXELS, LithiumSupportState.NO_CONFLICT, true);
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (!super.shouldApplyMixin(targetClassName, mixinClassName)) {
            return false;
        }
        if (HAS_MORE_CULLING) {
            if (!loggedMoreCulling) {
                loggedMoreCulling = true;
                LOGGER.info("Releasing sprite pixels is disabled automatically: MoreCulling reads sprite images" +
                        " directly");
            }
            return false;
        }
        return true;
    }
}
