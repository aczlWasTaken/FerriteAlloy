package ferritealloy.mixin.lazydfu;

import com.mojang.datafixers.DSL;
import com.mojang.datafixers.DataFixerBuilder;
import ferritealloy.impl.LazyDataFixerTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Mixin(value = DataFixerBuilder.Result.class, remap = false)
public abstract class DataFixerResultMixin {
    @Inject(method = "optimize", at = @At("HEAD"), cancellable = true)
    private void ferritealloy$skipOptimize(
            Set<DSL.TypeReference> types, Executor executor, CallbackInfoReturnable<CompletableFuture<?>> cir
    ) {
        LazyDataFixerTypes.optimizeSkipped();
        cir.setReturnValue(CompletableFuture.completedFuture(null));
    }
}
