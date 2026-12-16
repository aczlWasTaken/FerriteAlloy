package ferritealloy.mixin.lightsharing;

import ferritealloy.impl.SingleplayerLightSharing;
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
    private static void ferritealloy$offerLightToLocalClient(
            ServerGamePacketListenerImpl listener, ServerLevel level, LevelChunk chunk, CallbackInfo ci
    ) {
        if (((ServerCommonPacketListenerImplLightAccess) listener).ferritealloy$lightSharingConnection().isMemoryConnection()) {
            SingleplayerLightSharing.offer(level.dimension(), chunk.getPos(), level.getLightEngine());
        }
    }
}
