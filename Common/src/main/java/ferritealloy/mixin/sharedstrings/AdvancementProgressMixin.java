package ferritealloy.mixin.sharedstrings;

import ferritealloy.impl.SharedStrings;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.advancements.CriterionProgress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.Map;

@Mixin(AdvancementProgress.class)
public class AdvancementProgressMixin {
    @ModifyArg(
            method = "lambda$static$7",
            at = @At(value = "INVOKE", target = "Ljava/util/HashMap;<init>(Ljava/util/Map;)V"),
            index = 0
    )
    private static Map<String, CriterionProgress> ferritealloy$shareSavedNames(Map<String, CriterionProgress> criteria) {
        return SharedStrings.internKeys(criteria);
    }

    @ModifyArg(
            method = "fromNetwork",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/advancements/AdvancementProgress;<init>(Ljava/util/Map;)V"
            ),
            index = 0
    )
    private static Map<String, CriterionProgress> ferritealloy$shareNetworkNames(
            Map<String, CriterionProgress> criteria
    ) {
        return SharedStrings.internKeys(criteria);
    }
}
