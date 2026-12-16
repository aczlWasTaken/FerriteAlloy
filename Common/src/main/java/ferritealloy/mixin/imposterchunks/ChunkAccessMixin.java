package ferritealloy.mixin.imposterchunks;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.lighting.ChunkSkyLightSources;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChunkAccess.class)
public abstract class ChunkAccessMixin {
    @WrapOperation(
            method = "<init>",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/chunk/ChunkAccess;replaceMissingSections(Lnet/minecraft/world/level/chunk/PalettedContainerFactory;[Lnet/minecraft/world/level/chunk/LevelChunkSection;)V"
            )
    )
    private void ferritealloy$noImposterSections(
            PalettedContainerFactory factory, LevelChunkSection[] sections, Operation<Void> original
    ) {
        if (!ferritealloy$isImposter()) {
            original.call(factory, sections);
        }
    }

    @WrapOperation(
            method = "<init>",
            at = @At(
                    value = "NEW",
                    target = "(Lnet/minecraft/world/level/LevelHeightAccessor;)Lnet/minecraft/world/level/lighting/ChunkSkyLightSources;"
            )
    )
    private ChunkSkyLightSources ferritealloy$noImposterSkyLight(
            LevelHeightAccessor heightAccessor, Operation<ChunkSkyLightSources> original
    ) {
        return ferritealloy$isImposter() ? null : original.call(heightAccessor);
    }

    @WrapOperation(
            method = "<init>",
            at = @At(value = "NEW", target = "()Lit/unimi/dsi/fastutil/objects/Object2ObjectOpenHashMap;")
    )
    private Object2ObjectOpenHashMap<?, ?> ferritealloy$smallImposterBlockEntityMap(
            Operation<Object2ObjectOpenHashMap<?, ?>> original
    ) {
        return ferritealloy$isImposter() ? new Object2ObjectOpenHashMap<>(0) : original.call();
    }

    @Unique
    private boolean ferritealloy$isImposter() {
        return (Object) this instanceof ImposterProtoChunk;
    }
}
