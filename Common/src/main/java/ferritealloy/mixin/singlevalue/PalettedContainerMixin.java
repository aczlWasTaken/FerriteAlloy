package ferritealloy.mixin.singlevalue;

import ferritealloy.impl.SingleValueContainers;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PalettedContainer.class)
public class PalettedContainerMixin {
    @Inject(
            method = {
                    "<init>(Ljava/lang/Object;Lnet/minecraft/world/level/chunk/Strategy;)V",
                    "<init>(Lnet/minecraft/world/level/chunk/PalettedContainer;)V",
                    "<init>(Lnet/minecraft/world/level/chunk/Strategy;Lnet/minecraft/world/level/chunk/Configuration;Lnet/minecraft/util/BitStorage;Lnet/minecraft/world/level/chunk/Palette;)V",
            },
            at = @At("TAIL")
    )
    private void ferritealloy$shareAfterConstruction(CallbackInfo ci) {
        SingleValueContainers.share((PalettedContainer<?>) (Object) this);
    }

    @Inject(method = "fromInitializer", at = @At("RETURN"))
    private static void ferritealloy$shareInitialized(CallbackInfoReturnable<PalettedContainer<?>> cir) {
        SingleValueContainers.share(cir.getReturnValue());
    }

    @Inject(method = "read", at = @At("HEAD"))
    private void ferritealloy$unshareBeforeRead(CallbackInfo ci) {
        SingleValueContainers.unshare((PalettedContainer<?>) (Object) this);
    }

    @Inject(method = "read", at = @At("TAIL"))
    private void ferritealloy$shareAfterRead(CallbackInfo ci) {
        SingleValueContainers.share((PalettedContainer<?>) (Object) this);
    }
}
