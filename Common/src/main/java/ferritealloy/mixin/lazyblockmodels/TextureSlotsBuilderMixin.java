package ferritealloy.mixin.lazyblockmodels;

import ferritealloy.impl.UnbakedModelInterner;
import ferritealloy.mixin.config.FerriteConfig;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(TextureSlots.Data.Builder.class)
public class TextureSlotsBuilderMixin {
    @ModifyVariable(method = "addTexture", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private String ferritealloy$shareSlotName(String name) {
        return FerriteConfig.SHARE_LAZY_MODEL_IDS.isEnabled() ? UnbakedModelInterner.string(name) : name;
    }

    @ModifyVariable(method = "addTexture", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private Material ferritealloy$shareMaterial(Material material) {
        return FerriteConfig.SHARE_LAZY_MODEL_IDS.isEnabled() ? UnbakedModelInterner.material(material) : material;
    }

    @ModifyVariable(method = "addReference", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private String ferritealloy$shareReferencingName(String name) {
        return FerriteConfig.SHARE_LAZY_MODEL_IDS.isEnabled() ? UnbakedModelInterner.string(name) : name;
    }

    @ModifyVariable(method = "addReference", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private String ferritealloy$shareTarget(String target) {
        return FerriteConfig.SHARE_LAZY_MODEL_IDS.isEnabled() ? UnbakedModelInterner.string(target) : target;
    }
}
