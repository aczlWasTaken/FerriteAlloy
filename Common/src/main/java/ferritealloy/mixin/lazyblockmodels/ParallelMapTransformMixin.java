package ferritealloy.mixin.lazyblockmodels;

import ferritealloy.impl.LazyBlockStateModels;
import net.minecraft.util.thread.ParallelMapTransform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.BiFunction;

@Mixin(ParallelMapTransform.class)
public class ParallelMapTransformMixin {
    @Inject(
            method = "schedule(Ljava/util/Map;Ljava/util/function/BiFunction;ILjava/util/concurrent/Executor;)Ljava/util/concurrent/CompletableFuture;",
            at = @At("HEAD"),
            cancellable = true
    )
    private static <K, U, V> void ferritealloy$bakeLazily(
            Map<K, U> input, BiFunction<K, U, V> operation, int maxTaskCount, Executor executor,
            CallbackInfoReturnable<CompletableFuture<Map<K, V>>> cir
    ) {
        if (input instanceof LazyBlockStateModels.Pending<K, U> pending) {
            cir.setReturnValue(CompletableFuture.completedFuture(pending.bakeLazily(operation)));
        }
    }
}
