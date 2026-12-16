package ferritealloy.mixin.climate;

import ferritealloy.impl.ClimateParameters;
import net.minecraft.world.level.biome.Climate;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.world.level.biome.Climate$RTree$Node")
public class RTreeNodeMixin {
    @Shadow
    @Final
    protected Climate.Parameter[] parameterSpace;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void ferritealloy$shareRanges(CallbackInfo ci) {
        ClimateParameters.internAll(this.parameterSpace);
    }
}
