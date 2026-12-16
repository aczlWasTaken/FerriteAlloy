package ferritealloy.mixin.chunkcollections;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import ferritealloy.impl.SmallChunkCollections;
import it.unimi.dsi.fastutil.Hash;
import it.unimi.dsi.fastutil.objects.ObjectOpenCustomHashSet;
import net.minecraft.world.ticks.ProtoChunkTicks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ProtoChunkTicks.class)
public abstract class ProtoChunkTicksMixin {
    @WrapOperation(
            method = "<init>()V",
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
