package ferritealloy.mixin.lazyblockmodels;

import com.google.gson.JsonObject;
import ferritealloy.impl.UnbakedModelInterner;
import ferritealloy.mixin.config.FerriteConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.client.resources.model.cuboid.CuboidFace$Deserializer")
public class CuboidFaceDeserializerMixin {
    @Inject(method = "getTexture", at = @At("RETURN"), cancellable = true)
    private static void ferritealloy$shareTextureName(JsonObject json, CallbackInfoReturnable<String> cir) {
        if (FerriteConfig.SHARE_LAZY_MODEL_IDS.isEnabled()) {
            cir.setReturnValue(UnbakedModelInterner.string(cir.getReturnValue()));
        }
    }
}
