package ferritealloy.mixin.occlusionfaces;

import ferritealloy.impl.OcclusionFaces;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateBaseMixin {
    @Shadow
    @Final
    private static VoxelShape[] EMPTY_OCCLUSION_SHAPES;
    @Shadow
    @Final
    private static VoxelShape[] FULL_BLOCK_OCCLUSION_SHAPES;
    @Shadow
    private VoxelShape occlusionShape;
    @Shadow
    private VoxelShape[] occlusionShapesByFace;

    @Inject(method = "initCache", at = @At("TAIL"))
    private void ferritealloy$shareOcclusionFaces(CallbackInfo ci) {
        VoxelShape[] byFace = this.occlusionShapesByFace;
        if (byFace != EMPTY_OCCLUSION_SHAPES && byFace != FULL_BLOCK_OCCLUSION_SHAPES) {
            this.occlusionShapesByFace = OcclusionFaces.share(this.occlusionShape, byFace);
        }
    }
}
