package ferritealloy.mixin.unifont;

import com.mojang.blaze3d.font.UnbakedGlyph;
import ferritealloy.impl.PackedUnihexGlyphs;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.client.gui.font.CodepointMap;
import net.minecraft.client.gui.font.providers.UnihexProvider;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(UnihexProvider.class)
public class UnihexProviderMixin {
    @Shadow
    @Final
    private CodepointMap<?> glyphs;

    @Unique
    private PackedUnihexGlyphs ferritealloy$packed;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void ferritealloy$packGlyphs(CallbackInfo ci) {
        PackedUnihexGlyphs packed = PackedUnihexGlyphs.pack(this.glyphs);
        if (packed != null) {
            this.ferritealloy$packed = packed;
            this.glyphs.clear();
        }
    }

    @Inject(method = "getGlyph", at = @At("HEAD"), cancellable = true)
    private void ferritealloy$getPackedGlyph(int codepoint, CallbackInfoReturnable<UnbakedGlyph> cir) {
        if (this.ferritealloy$packed != null) {
            cir.setReturnValue(this.ferritealloy$packed.get(codepoint));
        }
    }

    @Inject(method = "getSupportedGlyphs", at = @At("HEAD"), cancellable = true)
    private void ferritealloy$getPackedCodepoints(CallbackInfoReturnable<IntSet> cir) {
        if (this.ferritealloy$packed != null) {
            cir.setReturnValue(this.ferritealloy$packed.supportedCodepoints());
        }
    }
}
