package ferritealloy.mixin.imposterchunks;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Set;

@Mixin(ImposterProtoChunk.class)
public abstract class ImposterProtoChunkMixin {
    @Shadow
    @Final
    private LevelChunk wrapped;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void ferritealloy$useWrappedChunkData(LevelChunk wrapped, CallbackInfo ci) {
        ChunkAccessFields self = (ChunkAccessFields) this;
        self.ferritealloy$setSections(wrapped.getSections());
        self.ferritealloy$setSkyLightSources(wrapped.getSkyLightSources());
    }

    public Set<Holder<Biome>> collectBiomesInPalette(Set<Holder<Biome>> output) {
        if (wrapped.getSectionsCount() > 0) {
            output.add(wrapped.getLevel().palettedContainerFactory().defaultBiome());
        }
        return output;
    }
}
