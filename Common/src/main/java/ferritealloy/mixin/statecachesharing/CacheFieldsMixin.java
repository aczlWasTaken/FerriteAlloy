package ferritealloy.mixin.statecachesharing;

import ferritealloy.ducks.BlockStateCacheFields;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "net.minecraft.world.level.block.state.BlockBehaviour$BlockStateBase$Cache")
public abstract class CacheFieldsMixin implements BlockStateCacheFields {
    @Shadow
    @Final
    protected boolean largeCollisionShape;
    @Shadow
    @Final
    protected boolean isCollisionShapeFullBlock;

    @Override
    public boolean ferritealloy$largeCollisionShape() {
        return this.largeCollisionShape;
    }

    @Override
    public boolean ferritealloy$isCollisionShapeFullBlock() {
        return this.isCollisionShapeFullBlock;
    }
}
