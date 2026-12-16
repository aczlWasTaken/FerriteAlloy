package ferritealloy.mixin.threaddetec;

import ferritealloy.ducks.SmallThreadDetectable;
import ferritealloy.util.SmallThreadingDetector;
import net.minecraft.util.ThreadingDetector;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PalettedContainer.class)
public class PalettedContainerMixin implements SmallThreadDetectable {
    @Shadow
    @Final
    @Mutable
    private ThreadingDetector threadingDetector;

    @Inject(
            method = {
                    "<init>(Ljava/lang/Object;Lnet/minecraft/world/level/chunk/Strategy;)V",
                    "<init>(Lnet/minecraft/world/level/chunk/PalettedContainer;)V",
                    "<init>(Lnet/minecraft/world/level/chunk/Strategy;Lnet/minecraft/world/level/chunk/Configuration;Lnet/minecraft/util/BitStorage;Lnet/minecraft/world/level/chunk/Palette;)V",
                    "<init>(Ljava/lang/Object;Lnet/minecraft/world/level/chunk/Strategy;I)V",
                    "<init>(Lnet/minecraft/world/level/chunk/Strategy;I)V",
            },
            at = @At("TAIL")
    )
    public void redirectBuildThreadingDetector(CallbackInfo ci) {
        this.threadingDetector = null;
    }

    @Overwrite
    public void acquire() {
        SmallThreadingDetector.acquire(this, "PalettedContainer");
    }

    @Overwrite
    public void release() {
        SmallThreadingDetector.release(this);
    }

    @Override
    public ThreadingDetector ferritealloy$getLockToken() {
        return threadingDetector;
    }

    @Override
    public void ferritealloy$setLockToken(ThreadingDetector token) {
        threadingDetector = token;
    }
}
