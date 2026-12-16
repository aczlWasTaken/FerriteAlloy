package ferritealloy.mixin.lazyblockmodels;

import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteMixinConfig;

public class Config extends FerriteMixinConfig {
    private static final String MORE_CULLING = "ca.fxco.moreculling.MoreCulling";
    private static final boolean HAS_MORE_CULLING = hasClass(MORE_CULLING);
    private static boolean loggedMoreCulling;

    public Config() {
        super(FerriteConfig.LAZY_BLOCK_STATE_MODELS, LithiumSupportState.NO_CONFLICT, true);
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (!super.shouldApplyMixin(targetClassName, mixinClassName)) {
            return false;
        }
        if (HAS_MORE_CULLING) {
            if (!loggedMoreCulling) {
                loggedMoreCulling = true;
                LOGGER.info("Lazy block state models are disabled automatically: MoreCulling bakes every block" +
                        " state's model on each resource reload, so they would only cost memory");
            }
            return false;
        }
        return true;
    }
}
