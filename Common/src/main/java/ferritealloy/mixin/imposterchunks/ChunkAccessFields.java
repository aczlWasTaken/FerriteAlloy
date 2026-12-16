package ferritealloy.mixin.imposterchunks;

import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.lighting.ChunkSkyLightSources;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ChunkAccess.class)
public interface ChunkAccessFields {
    @Accessor("sections")
    @Mutable
    void ferritealloy$setSections(LevelChunkSection[] sections);

    @Accessor("skyLightSources")
    void ferritealloy$setSkyLightSources(ChunkSkyLightSources sources);
}
