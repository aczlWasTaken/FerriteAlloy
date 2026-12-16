package ferritealloy.mixin.fastmap;

import ferritealloy.ducks.FastMapStateHolder;
import ferritealloy.fastmap.FastMap;
import ferritealloy.impl.FastMapStateHolderImpl;
import ferritealloy.mixin.config.FerriteConfig;
import net.minecraft.world.level.block.state.StateHolder;
import net.minecraft.world.level.block.state.properties.Property;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = StateHolder.class, priority = 900)
public abstract class FastMapStateHolderMixin<O, S> implements FastMapStateHolder<S> {
    @Shadow
    @Final
    @Mutable
    private Comparable<?>[] propertyValues;
    @Shadow
    @Final
    protected O owner;

    @Shadow
    public abstract boolean isSingletonState();

    @Unique
    private int ferritealloy_globalTableIndex;
    @Unique
    private FastMap<S> ferritealloy_globalTable;

    @Overwrite
    private <T extends Comparable<T>, V extends T> S setValueInternal(Property<T> property, int propertyIndex, V value) {
        int valueIndex = property.getInternalIndex(value);
        if (valueIndex < 0) {
            throw new IllegalArgumentException("Cannot set property " + property + " to " + value + " on " + this.owner + ", it is not an allowed value");
        } else {
            return ferritealloy_globalTable.with(this.ferritealloy_globalTableIndex, propertyIndex, valueIndex);
        }
    }

    @Overwrite
    void initializeNeighbors(S[][] neighbors) {
        if (!this.isSingletonState()) {
            throw new UnsupportedOperationException("Neighbor arrays are replaced by FerriteAlloy. This function should only be called for singleton states.");
        }
    }

    @Redirect(
            method = {"getNullableValue", "lambda$getValues$0"},
            at = @At(
                    value = "FIELD",
                    target = "Lnet/minecraft/world/level/block/state/StateHolder;propertyValues:[Ljava/lang/Comparable;",
                    opcode = Opcodes.GETFIELD,
                    args = "array=get"
            )
    )
    private Comparable<?> redirectPropertyValueAccess(Comparable<?>[] values, int index) {
        return FastMapStateHolderImpl.getPropertyValue(
                values, ferritealloy_globalTable, ferritealloy_globalTableIndex, index
        );
    }

    @Override
    public void ferritealloy_setStateMap(FastMap<S> stateMap, int tableIndex) {
        ferritealloy_globalTable = stateMap;
        ferritealloy_globalTableIndex = tableIndex;
        if (FerriteConfig.PROPERTY_MAP.isEnabled()) {
            this.propertyValues = null;
        }
    }
}
