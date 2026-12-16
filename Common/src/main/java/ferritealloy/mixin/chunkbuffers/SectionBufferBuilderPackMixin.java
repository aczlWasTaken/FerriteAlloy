package ferritealloy.mixin.chunkbuffers;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SectionBufferBuilderPack.class)
public class SectionBufferBuilderPackMixin {
    @Unique
    private static final int INITIAL_SIZE = 256 * 1024;

    @ModifyExpressionValue(
            method = "lambda$new$0",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/chunk/ChunkSectionLayer;bufferSize()I"
            )
    )
    private static int ferritealloy$startSmall(int bufferSize) {
        return Math.min(bufferSize, INITIAL_SIZE);
    }
}
