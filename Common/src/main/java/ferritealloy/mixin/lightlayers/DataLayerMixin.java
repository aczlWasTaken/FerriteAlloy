package ferritealloy.mixin.lightlayers;

import ferritealloy.impl.UniformLightLayers;
import net.minecraft.world.level.chunk.DataLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DataLayer.class)
public class DataLayerMixin {
    @Shadow
    protected byte[] data;
    @Shadow
    private int defaultValue;

    @Inject(method = "<init>([B)V", at = @At("RETURN"))
    private void ferritealloy$collapseUniform(byte[] bytes, CallbackInfo ci) {
        int value = UniformLightLayers.uniformNonZeroValue(bytes);
        if (value > 0) {
            this.defaultValue = value;
            this.data = null;
        }
    }
}
