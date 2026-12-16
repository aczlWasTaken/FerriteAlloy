package ferritealloy.mixin.pendingticks;

import ferritealloy.impl.PendingTicks;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.SavedTick;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(LevelChunkTicks.class)
public abstract class LevelChunkTicksMixin<T> {
    @Shadow
    private List<SavedTick<T>> pendingTicks;

    @Inject(method = "<init>(Ljava/util/List;)V", at = @At("TAIL"))
    private void ferritealloy$packPendingTicks(List<SavedTick<T>> ticks, CallbackInfo ci) {
        pendingTicks = PendingTicks.pack(pendingTicks);
    }
}
