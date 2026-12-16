package ferritealloy.mixin.sharedstrings;

import ferritealloy.impl.SharedStrings;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.advancements.CriterionProgress;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

@Mixin(AdvancementProgress.class)
public class AdvancementProgressMixin {
    @Shadow
    @Final
    @Mutable
    private Map<String, CriterionProgress> criteria;

    @Inject(method = "<init>(Ljava/util/Map;)V", at = @At("RETURN"))
    private void ferritealloy$shareNames(Map<String, CriterionProgress> decoded, CallbackInfo ci) {
        this.criteria = SharedStrings.internKeys(this.criteria);
    }
}
