package ferritealloy.mixin.lazyblockmodels;

import ferritealloy.impl.LazyBlockStateModels;
import ferritealloy.impl.LazyModelInterner;
import ferritealloy.impl.UnbakedModelInterner;
import ferritealloy.impl.UnbakedModelSharing;
import ferritealloy.mixin.config.FerriteConfig;
import net.minecraft.client.renderer.item.ClientItem;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.Map;

@Mixin(ModelBakery.class)
public class ModelBakeryMixin {
    @Shadow
    @Final
    @Mutable
    private Map<Identifier, ClientItem> clientInfos;

    @Unique
    private LazyModelInterner ferritealloy$interner;

    @ModifyArg(
            method = "bakeModels",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/resources/model/ModelBakery$ModelBakerImpl;<init>(Lnet/minecraft/client/resources/model/ModelBakery;Lnet/minecraft/client/resources/model/sprite/MaterialBaker;Lnet/minecraft/client/resources/model/ModelBaker$Interner;Lnet/minecraft/client/resources/model/ModelBakery$MissingModels;)V"
            ),
            index = 2
    )
    private ModelBaker.Interner ferritealloy$wrapInterner(ModelBaker.Interner interner) {
        ferritealloy$interner = new LazyModelInterner(interner);
        return ferritealloy$interner;
    }

    @ModifyArg(
            method = "bakeModels",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/util/thread/ParallelMapTransform;schedule(Ljava/util/Map;Ljava/util/function/BiFunction;Ljava/util/concurrent/Executor;)Ljava/util/concurrent/CompletableFuture;",
                    ordinal = 0
            ),
            index = 0
    )
    private Map<?, ?> ferritealloy$bakeBlockStatesLazily(Map<?, ?> unbakedBlockStateModels) {
        if (FerriteConfig.SHARE_LAZY_MODEL_IDS.isEnabled()) {
            UnbakedModelSharing.shareQuietly(unbakedBlockStateModels);
        }
        LazyModelInterner interner = ferritealloy$interner;
        return LazyBlockStateModels.pending(unbakedBlockStateModels, () -> {
            if (interner != null) {
                interner.finishLoading();
            }
            UnbakedModelInterner.clear();
            clientInfos = Map.of();
        });
    }
}
