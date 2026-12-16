package ferritealloy.mixin.climate;

import ferritealloy.impl.ClimateParameters;
import net.minecraft.world.level.biome.Climate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Climate.Parameter.class)
public class ParameterMixin {
    @Inject(
            method = {
                    "point(F)Lnet/minecraft/world/level/biome/Climate$Parameter;",
                    "span(FF)Lnet/minecraft/world/level/biome/Climate$Parameter;",
                    "span(Lnet/minecraft/world/level/biome/Climate$Parameter;Lnet/minecraft/world/level/biome/Climate$Parameter;)Lnet/minecraft/world/level/biome/Climate$Parameter;",
            },
            at = @At("RETURN"),
            cancellable = true
    )
    private static void ferritealloy$shareStatic(CallbackInfoReturnable<Climate.Parameter> cir) {
        cir.setReturnValue(ClimateParameters.intern(cir.getReturnValue()));
    }

    @Inject(
            method = "span(Lnet/minecraft/world/level/biome/Climate$Parameter;)Lnet/minecraft/world/level/biome/Climate$Parameter;",
            at = @At("RETURN"),
            cancellable = true
    )
    private void ferritealloy$shareSpan(CallbackInfoReturnable<Climate.Parameter> cir) {
        cir.setReturnValue(ClimateParameters.intern(cir.getReturnValue()));
    }
}
