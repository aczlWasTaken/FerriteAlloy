package ferritealloy.mixin.lazyblockmodels;

import ferritealloy.impl.LazyBlockStateModels;
import ferritealloy.impl.UnbakedModelInterner;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.concurrent.Executor;

@Mixin(ModelManager.class)
public class ModelManagerMixin {
    @Unique
    private static final Logger ferritealloy$LOGGER = LoggerFactory.getLogger("ferritealloy");

    @Inject(method = "loadBlockModels", at = @At("HEAD"))
    private static void ferritealloy$startInterning(
            ResourceManager resourceManager, Executor executor, CallbackInfoReturnable<?> cir
    ) {
        UnbakedModelInterner.clear();
    }

    @Inject(method = "createBlockStateToModelDispatch", at = @At("HEAD"), cancellable = true)
    private static void ferritealloy$keepLazyMap(
            Map<BlockState, BlockStateModel> bakedModels, BlockStateModel missingModel,
            CallbackInfoReturnable<Map<BlockState, BlockStateModel>> cir
    ) {
        if (bakedModels instanceof LazyBlockStateModels<?, ?, ?> lazy) {
            for (Block block : BuiltInRegistries.BLOCK) {
                for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                    if (!lazy.hasModel(state)) {
                        ferritealloy$LOGGER.warn("Missing model for variant: '{}'", state);
                    }
                }
            }
            lazy.finishLoading();
            ferritealloy$LOGGER.info(
                    "Lazy block state models: {} of {} block state models baked while loading, the rest on first use",
                    lazy.bakedCount(), lazy.definitions()
            );
            cir.setReturnValue(bakedModels);
        }
    }
}
