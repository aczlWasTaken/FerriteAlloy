package ferritealloy.mixin.chunkcollections;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import ferritealloy.impl.SmallChunkCollections;
import it.unimi.dsi.fastutil.Hash;
import it.unimi.dsi.fastutil.objects.ObjectOpenCustomHashSet;
import net.minecraft.world.ticks.LevelChunkTicks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Comparator;
import java.util.PriorityQueue;

@Mixin(LevelChunkTicks.class)
public abstract class LevelChunkTicksMixin {
    @WrapOperation(
            method = {"<init>()V", "<init>(Ljava/util/List;)V"},
            at = @At(value = "NEW", target = "(Ljava/util/Comparator;)Ljava/util/PriorityQueue;")
    )
    private PriorityQueue<?> ferritealloy$smallTickQueue(
            Comparator<Object> order, Operation<PriorityQueue<?>> original
    ) {
        return SmallChunkCollections.tickQueue(order);
    }

    @WrapOperation(
            method = {"<init>()V", "<init>(Ljava/util/List;)V"},
            at = @At(
                    value = "NEW",
                    target = "(Lit/unimi/dsi/fastutil/Hash$Strategy;)Lit/unimi/dsi/fastutil/objects/ObjectOpenCustomHashSet;"
            )
    )
    private ObjectOpenCustomHashSet<?> ferritealloy$smallTickSet(
            Hash.Strategy<Object> strategy, Operation<ObjectOpenCustomHashSet<?>> original
    ) {
        return SmallChunkCollections.tickSet(strategy);
    }
}
