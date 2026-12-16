package ferritealloy.mixin.noisechunk;

import ferritealloy.impl.NoiseChunkRelease;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.NoiseChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ChunkAccess.class)
public abstract class ChunkAccessMixin implements NoiseChunkRelease.Holder {
    @Shadow
    protected NoiseChunk noiseChunk;

    @Override
    public void ferritealloy$releaseNoiseChunk() {
        this.noiseChunk = null;
    }
}
