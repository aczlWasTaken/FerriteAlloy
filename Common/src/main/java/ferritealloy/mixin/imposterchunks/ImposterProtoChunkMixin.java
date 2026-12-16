package ferritealloy.mixin.imposterchunks;

import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ImposterProtoChunk.class)
public abstract class ImposterProtoChunkMixin {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void ferritealloy$useWrappedChunkData(LevelChunk wrapped, boolean allowWrites, CallbackInfo ci) {
        ChunkAccessFields self = (ChunkAccessFields) this;
        self.ferritealloy$setSections(wrapped.getSections());
        self.ferritealloy$setSkyLightSources(wrapped.getSkyLightSources());
    }
}
