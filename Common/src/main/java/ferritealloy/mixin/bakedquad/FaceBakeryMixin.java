package ferritealloy.mixin.bakedquad;

import com.mojang.math.Quadrant;
import ferritealloy.ducks.QuadInterner;
import ferritealloy.impl.BakedQuadDeduplication;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.cuboid.CuboidFace;
import net.minecraft.client.resources.model.cuboid.CuboidRotation;
import net.minecraft.client.resources.model.cuboid.FaceBakery;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FaceBakery.class)
public class FaceBakeryMixin {
    @Inject(
            method = "bakeQuad(Lnet/minecraft/client/resources/model/ModelBaker$Interner;Lorg/joml/Vector3fc;Lorg/joml/Vector3fc;Lnet/minecraft/client/resources/model/cuboid/CuboidFace$UVs;Lcom/mojang/math/Quadrant;Lnet/minecraft/client/resources/model/geometry/BakedQuad$MaterialInfo;Lnet/minecraft/core/Direction;Lnet/minecraft/client/renderer/block/dispatch/ModelState;Lnet/minecraft/client/resources/model/cuboid/CuboidRotation;)Lnet/minecraft/client/resources/model/geometry/BakedQuad;",
            at = @At("RETURN"),
            cancellable = true
    )
    private static void ferritealloy$internQuad(
            ModelBaker.Interner interner, Vector3fc from, Vector3fc to, CuboidFace.UVs uvs, Quadrant uvRotation,
            BakedQuad.MaterialInfo materialInfo, Direction direction, ModelState modelState, CuboidRotation rotation,
            CallbackInfoReturnable<BakedQuad> cir
    ) {
        if (interner instanceof QuadInterner quads) {
            BakedQuad baked = cir.getReturnValue();
            BakedQuad shared = quads.ferritealloy$internQuad(baked);
            BakedQuadDeduplication.record(shared != baked);
            if (shared != baked) {
                cir.setReturnValue(shared);
            }
        }
    }
}
