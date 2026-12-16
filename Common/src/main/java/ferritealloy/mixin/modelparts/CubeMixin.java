package ferritealloy.mixin.modelparts;

import ferritealloy.impl.CubeDeduplication;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Set;

@Mixin(ModelPart.Cube.class)
public class CubeMixin {
    @Shadow
    @Final
    @Mutable
    public ModelPart.Polygon[] polygons;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void ferritealloy$shareGeometry(
            int texU, int texV,
            float originX, float originY, float originZ,
            float dimX, float dimY, float dimZ,
            float growX, float growY, float growZ,
            boolean mirror,
            float texWidth, float texHeight,
            Set<Direction> visibleFaces,
            CallbackInfo ci
    ) {
        CubeDeduplication.Key key = CubeDeduplication.key(
                texU, texV, originX, originY, originZ, dimX, dimY, dimZ, growX, growY, growZ, mirror,
                texWidth, texHeight, visibleFaces
        );
        this.polygons = CubeDeduplication.deduplicate(key, this.polygons);
    }
}
