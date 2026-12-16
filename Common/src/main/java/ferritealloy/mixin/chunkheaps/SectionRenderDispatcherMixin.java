package ferritealloy.mixin.chunkheaps;

import com.mojang.blaze3d.GraphicsWorkarounds;
import com.mojang.blaze3d.systems.GpuDevice;
import ferritealloy.impl.ChunkMeshHeaps;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(SectionRenderDispatcher.class)
public class SectionRenderDispatcherMixin {
    @ModifyArg(
            method = "lambda$new$0",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/vertex/UberGpuBuffer;<init>(Ljava/lang/String;IIILcom/mojang/blaze3d/systems/GpuDevice;ILcom/mojang/blaze3d/GraphicsWorkarounds;)V"
            ),
            index = 2
    )
    private static int ferritealloy$smallHeap(
            String name, int usage, int heapSize, int alignSize, GpuDevice gpuDevice, int stagingBufferSize,
            GraphicsWorkarounds workarounds
    ) {
        return ChunkMeshHeaps.heapSize(usage, heapSize, stagingBufferSize);
    }
}
