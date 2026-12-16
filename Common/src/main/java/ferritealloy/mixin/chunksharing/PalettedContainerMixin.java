package ferritealloy.mixin.chunksharing;

import ferritealloy.impl.SingleplayerChunkSharing;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PalettedContainer.class)
public class PalettedContainerMixin {
    @Inject(method = "getAndSet(ILjava/lang/Object;)Ljava/lang/Object;", at = @At("HEAD"), cancellable = true)
    private void ferritealloy$copyFrozenBeforeGetAndSet(int index, Object value, CallbackInfoReturnable<Object> cir) {
        if (SingleplayerChunkSharing.skipUnchangedWrite((PalettedContainer<?>) (Object) this, index, value)) {
            cir.setReturnValue(value);
        }
    }

    @Inject(method = "set(ILjava/lang/Object;)V", at = @At("HEAD"), cancellable = true)
    private void ferritealloy$copyFrozenBeforeSet(int index, Object value, CallbackInfo ci) {
        if (SingleplayerChunkSharing.skipUnchangedWrite((PalettedContainer<?>) (Object) this, index, value)) {
            ci.cancel();
        }
    }

    @Inject(method = "fillUnchecked", at = @At("HEAD"))
    private void ferritealloy$copyFrozenBeforeFill(CallbackInfo ci) {
        SingleplayerChunkSharing.beforeWrite((PalettedContainer<?>) (Object) this);
    }

    @Inject(method = "read", at = @At("HEAD"))
    private void ferritealloy$copyFrozenBeforeRead(CallbackInfo ci) {
        SingleplayerChunkSharing.beforeWrite((PalettedContainer<?>) (Object) this);
    }
}
