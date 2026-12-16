package ferritealloy.mixin.sharedstrings;

import ferritealloy.impl.SharedStrings;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementRequirements;
import net.minecraft.advancements.triggers.Criterion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.Map;

@Mixin(Advancement.class)
public class AdvancementMixin {
    private static final String CONSTRUCTOR = "Lnet/minecraft/advancements/Advancement;<init>(Ljava/util/Optional;"
            + "Ljava/util/Optional;Lnet/minecraft/advancements/AdvancementRewards;Ljava/util/Map;"
            + "Lnet/minecraft/advancements/AdvancementRequirements;Z)V";

    @ModifyArg(method = {"lambda$static$4", "lambda$static$6"}, at = @At(value = "INVOKE", target = CONSTRUCTOR), index = 3)
    private static Map<String, Criterion<?>> ferritealloy$shareCriterionNames(Map<String, Criterion<?>> criteria) {
        return SharedStrings.internKeys(criteria);
    }

    @ModifyArg(method = {"lambda$static$4", "lambda$static$6"}, at = @At(value = "INVOKE", target = CONSTRUCTOR), index = 4)
    private static AdvancementRequirements ferritealloy$shareRequirementNames(AdvancementRequirements requirements) {
        return SharedStrings.requirements(requirements);
    }
}
