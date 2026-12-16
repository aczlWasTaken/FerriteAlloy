package ferritealloy.mixin.dfucaches;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.datafixers.DSL;
import com.mojang.datafixers.DataFixerUpper;
import com.mojang.serialization.Dynamic;
import ferritealloy.impl.DataFixerCaches;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = DataFixerUpper.class, remap = false)
public abstract class DataFixerUpperMixin {
    @WrapMethod(method = "update")
    private <T> Dynamic<T> ferritealloy$trackUpgrade(
            DSL.TypeReference type, Dynamic<T> input, int version, int newVersion, Operation<Dynamic<T>> original
    ) {
        if (version >= newVersion) {
            return original.call(type, input, version, newVersion);
        }
        DataFixerCaches.upgradeStarted();
        long start = System.nanoTime();
        try {
            return original.call(type, input, version, newVersion);
        } finally {
            DataFixerCaches.recordUpgradeTime(System.nanoTime() - start);
            DataFixerCaches.upgradeFinished();
        }
    }
}
