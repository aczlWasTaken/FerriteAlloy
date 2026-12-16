package ferritealloy.mixin.chunkheaps;

import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteMixinConfig;

public class Config extends FerriteMixinConfig {
    public Config() {
        super(FerriteConfig.SMALL_CHUNK_MESH_HEAPS);
    }
}
