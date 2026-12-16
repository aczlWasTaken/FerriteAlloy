package ferritealloy.mixin.lightsharing;

import ferritealloy.ducks.FreezableData;
import net.minecraft.world.level.chunk.DataLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(DataLayer.class)
public class DataLayerMixin implements FreezableData {
    @Unique
    private volatile boolean ferritealloy$shared;

    @Override
    public boolean ferritealloy$isFrozen() {
        return ferritealloy$shared;
    }

    @Override
    public void ferritealloy$freeze() {
        ferritealloy$shared = true;
    }
}
