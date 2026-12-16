package ferritealloy.mixin.lightsharing;

import net.minecraft.network.Connection;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ServerCommonPacketListenerImpl.class)
public interface ServerCommonPacketListenerImplLightAccess {
    @Accessor("connection")
    Connection ferritealloy$lightSharingConnection();
}
