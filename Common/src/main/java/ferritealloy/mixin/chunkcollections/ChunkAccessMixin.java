package ferritealloy.mixin.chunkcollections;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import ferritealloy.impl.SmallChunkCollections;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChunkAccess.class)
public abstract class ChunkAccessMixin {
    @WrapOperation(
            method = "<init>",
            at = @At(value = "NEW", target = "()Lit/unimi/dsi/fastutil/objects/Object2ObjectOpenHashMap;")
    )
    private Object2ObjectOpenHashMap<?, ?> ferritealloy$smallClientBlockEntityMap(
            Operation<Object2ObjectOpenHashMap<?, ?>> original,
            @Local(argsOnly = true) LevelHeightAccessor heightAccessor
    ) {
        return SmallChunkCollections.isClientChunk(heightAccessor)
                ? SmallChunkCollections.blockEntityMap()
                : original.call();
    }
}
