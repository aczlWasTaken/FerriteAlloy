package ferritealloy;

import net.fabricmc.loader.api.FabricLoader;

public class PlatformHooks implements IPlatformHooks {
    @Override
    public String computeBlockstateCacheFieldName() {
        return FabricLoader.getInstance()
                .getMappingResolver()
                .mapFieldName(
                        "official",
                        "net.minecraft.world.level.block.state.BlockBehaviour$BlockStateBase",
                        "cache",
                        "Lnet.minecraft.world.level.block.state.BlockBehaviour$BlockStateBase$Cache;"
                );
    }

    @Override
    public boolean isModLoaded(String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }
}
