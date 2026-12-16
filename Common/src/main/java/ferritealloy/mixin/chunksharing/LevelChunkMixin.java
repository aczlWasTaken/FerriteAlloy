package ferritealloy.mixin.chunksharing;

import ferritealloy.impl.SingleplayerChunkSharing;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelChunk.class)
public class LevelChunkMixin {
    @Shadow
    @Final
    private Level level;

    @Inject(method = "replaceWithPacketData", at = @At("TAIL"))
    private void ferritealloy$adoptServerSections(CallbackInfo ci) {
        if (level.isClientSide()) {
            SingleplayerChunkSharing.adopt(level.dimension(), (LevelChunk) (Object) this);
        }
    }
}
