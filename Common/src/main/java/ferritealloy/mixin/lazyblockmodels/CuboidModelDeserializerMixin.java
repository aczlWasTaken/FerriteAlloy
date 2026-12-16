package ferritealloy.mixin.lazyblockmodels;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import ferritealloy.impl.UnbakedModelInterner;
import ferritealloy.mixin.config.FerriteConfig;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.client.resources.model.cuboid.CuboidModel$Deserializer")
public class CuboidModelDeserializerMixin {
    @ModifyExpressionValue(
            method = "deserialize(Lcom/google/gson/JsonElement;Ljava/lang/reflect/Type;Lcom/google/gson/JsonDeserializationContext;)Lnet/minecraft/client/resources/model/cuboid/CuboidModel;",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/resources/Identifier;parse(Ljava/lang/String;)Lnet/minecraft/resources/Identifier;"
            )
    )
    private Identifier ferritealloy$shareParentId(Identifier id) {
        return FerriteConfig.SHARE_LAZY_MODEL_IDS.isEnabled() ? UnbakedModelInterner.id(id) : id;
    }
}
