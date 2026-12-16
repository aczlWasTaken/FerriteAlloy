package ferritealloy.mixin.lightsharing;

import ferritealloy.impl.SingleplayerLightSharing;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.SectionPos;
import net.minecraft.network.protocol.game.ClientboundLightUpdatePacketData;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.DataLayer;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class ClientPacketListenerMixin {
    @Shadow
    private ClientLevel level;

    @ModifyArg(
            method = "readSectionList",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/lighting/LevelLightEngine;queueSectionData(Lnet/minecraft/world/level/LightLayer;Lnet/minecraft/core/SectionPos;Lnet/minecraft/world/level/chunk/DataLayer;)V"
            ),
            index = 2
    )
    private DataLayer ferritealloy$adoptServerLight(LightLayer type, SectionPos pos, DataLayer received) {
        return level == null ? received : SingleplayerLightSharing.adopt(level.dimension(), type, pos, received);
    }

    @Inject(method = "applyLightData", at = @At("TAIL"))
    private void ferritealloy$finishLightOffer(
            int chunkX, int chunkZ, ClientboundLightUpdatePacketData data, boolean update, CallbackInfo ci
    ) {
        if (level != null) {
            SingleplayerLightSharing.finishChunk(level.dimension(), chunkX, chunkZ);
        }
    }

    @Inject(
            method = "handleRespawn",
            at = @At(
                    value = "FIELD",
                    target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;level:Lnet/minecraft/client/multiplayer/ClientLevel;",
                    opcode = Opcodes.PUTFIELD
            )
    )
    private void ferritealloy$dropOldDimensionOffers(ClientboundRespawnPacket packet, CallbackInfo ci) {
        if (level != null) {
            SingleplayerLightSharing.dropDimension(level.dimension());
        }
    }
}
