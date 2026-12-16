package ferritealloy.mixin.chunkcollections;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import ferritealloy.impl.SmallChunkCollections;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelChunk.class)
public abstract class LevelChunkMixin {
    @WrapOperation(
            method = "<init>(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/ChunkPos;"
                    + "Lnet/minecraft/world/level/chunk/UpgradeData;Lnet/minecraft/world/ticks/LevelChunkTicks;"
                    + "Lnet/minecraft/world/ticks/LevelChunkTicks;J[Lnet/minecraft/world/level/chunk/LevelChunkSection;"
                    + "Lnet/minecraft/world/level/chunk/LevelChunk$PostLoadProcessor;"
                    + "Lnet/minecraft/world/level/levelgen/blending/BlendingData;)V",
            at = @At(value = "NEW", target = "()Lit/unimi/dsi/fastutil/ints/Int2ObjectOpenHashMap;")
    )
    private Int2ObjectOpenHashMap<?> ferritealloy$smallListenerSections(Operation<Int2ObjectOpenHashMap<?>> original) {
        return SmallChunkCollections.sectionMap();
    }
}
