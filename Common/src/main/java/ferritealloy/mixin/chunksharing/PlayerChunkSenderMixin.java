package ferritealloy.mixin.chunksharing;

import ferritealloy.impl.SingleplayerChunkSharing;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.PlayerChunkSender;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerChunkSender.class)
public class PlayerChunkSenderMixin {
    @Inject(method = "sendChunk", at = @At("TAIL"))
    private static void ferritealloy$offerToLocalClient(
            ServerGamePacketListenerImpl listener, ServerLevel level, LevelChunk chunk, CallbackInfo ci
    ) {
        if (((ServerCommonPacketListenerImplAccess) listener).ferritealloy$getConnection().isMemoryConnection()) {
            SingleplayerChunkSharing.offer(level.dimension(), chunk);
        }
    }
}
