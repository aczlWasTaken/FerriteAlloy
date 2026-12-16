package ferritealloy.mixin.pendingtickprobes;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import ferritealloy.impl.PendingTicks;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.SavedTick;
import net.minecraft.world.ticks.ScheduledTick;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Set;

@Mixin(LevelChunkTicks.class)
public abstract class LevelChunkTicksMixin<T> {
    @Shadow
    @Final
    private Set<ScheduledTick<?>> ticksPerPosition;
    @Shadow
    private List<SavedTick<T>> pendingTicks;

    @Unique
    private boolean ferritealloy$probesMissing;

    @WrapOperation(
            method = "<init>(Ljava/util/List;)V",
            at = @At(value = "INVOKE", target = "Ljava/util/Set;add(Ljava/lang/Object;)Z")
    )
    private boolean ferritealloy$skipProbe(Set<Object> set, Object probe, Operation<Boolean> original) {
        ferritealloy$probesMissing = true;
        return true;
    }

    @Unique
    private void ferritealloy$addMissingProbes() {
        if (ferritealloy$probesMissing) {
            ferritealloy$probesMissing = false;
            PendingTicks.addProbes(ticksPerPosition, pendingTicks);
        }
    }

    @Inject(method = {"schedule", "unpack"}, at = @At("HEAD"))
    private void ferritealloy$beforeScheduling(CallbackInfo ci) {
        ferritealloy$addMissingProbes();
    }

    @Inject(method = "hasScheduledTick", at = @At("HEAD"))
    private void ferritealloy$beforeQuery(CallbackInfoReturnable<Boolean> cir) {
        ferritealloy$addMissingProbes();
    }
}
