package ferritealloy.mixin.chunksharing;

import ferritealloy.ducks.FreezableData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(targets = "net.minecraft.world.level.chunk.PalettedContainer$Data")
public class DataMixin implements FreezableData {
    @Unique
    private volatile boolean ferritealloy$frozen;

    @Override
    public boolean ferritealloy$isFrozen() {
        return ferritealloy$frozen;
    }

    @Override
    public void ferritealloy$freeze() {
        ferritealloy$frozen = true;
    }
}
