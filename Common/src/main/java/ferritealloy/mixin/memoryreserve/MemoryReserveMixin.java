package ferritealloy.mixin.memoryreserve;

import net.minecraft.util.MemoryReserve;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MemoryReserve.class)
public class MemoryReserveMixin {
    @Inject(method = "allocate", at = @At("HEAD"), cancellable = true)
    private static void ferritealloy$skipReserve(CallbackInfo ci) {
        ci.cancel();
    }
}
