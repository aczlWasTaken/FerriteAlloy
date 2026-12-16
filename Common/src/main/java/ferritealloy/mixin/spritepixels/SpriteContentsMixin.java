package ferritealloy.mixin.spritepixels;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.Transparency;
import ferritealloy.ducks.SpritePixelOwner;
import ferritealloy.impl.SpritePixelRelease;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.util.ARGB;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SpriteContents.class)
public abstract class SpriteContentsMixin implements SpritePixelOwner {
    @Unique
    private static final NativeImage[] ferritealloy$NO_IMAGES = new NativeImage[0];

    @Shadow
    @Final
    private NativeImage originalImage;
    @Shadow
    private NativeImage[] byMipLevel;
    @Shadow
    @Final
    private int width;
    @Shadow
    @Final
    private int height;
    @Shadow
    @Final
    private Transparency transparency;

    @Shadow
    public abstract boolean isAnimated();

    @Unique
    private long[] ferritealloy$mask;
    @Unique
    private volatile boolean ferritealloy$released;

    @Override
    public long ferritealloy$releasePixels() {
        if (ferritealloy$released || isAnimated() || originalImage.isClosed()
                || originalImage.format() != NativeImage.Format.RGBA
                || originalImage.getWidth() != width || originalImage.getHeight() != height) {
            return 0;
        }
        NativeImage image = originalImage;
        long[] mask = transparency.isOpaque()
                ? null
                : SpritePixelRelease.buildMask(width, height, (x, y) -> ARGB.alpha(image.getPixel(x, y)));
        ferritealloy$mask = mask;
        ferritealloy$released = true;
        long freed = ferritealloy$close(originalImage);
        for (NativeImage mip : byMipLevel) {
            freed += ferritealloy$close(mip);
        }
        byMipLevel = ferritealloy$NO_IMAGES;
        SpritePixelRelease.released(freed, SpritePixelRelease.maskBytes(mask));
        return freed;
    }

    @Unique
    private static long ferritealloy$close(NativeImage image) {
        if (image == null || image.isClosed()) {
            return 0;
        }
        long bytes = (long) image.getWidth() * image.getHeight() * image.format().components();
        image.close();
        return bytes;
    }

    @Inject(method = "isTransparent", at = @At("HEAD"), cancellable = true)
    private void ferritealloy$isTransparentFromMask(int frame, int x, int y, CallbackInfoReturnable<Boolean> cir) {
        if (ferritealloy$released) {
            SpritePixelRelease.lateQuery();
            cir.setReturnValue(SpritePixelRelease.isTransparent(ferritealloy$mask, width, height, x, y));
        }
    }

    @WrapOperation(
            method = "computeTransparency",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/platform/NativeImage;computeTransparency(IIII)Lcom/mojang/blaze3d/platform/Transparency;"
            )
    )
    private Transparency ferritealloy$transparencyFromMask(
            NativeImage image, int x0, int y0, int x1, int y1, Operation<Transparency> original
    ) {
        if (!ferritealloy$released) {
            return original.call(image, x0, y0, x1, y1);
        }
        SpritePixelRelease.lateQuery();
        int found = SpritePixelRelease.transparency(ferritealloy$mask, width, height, x0, y0, x1, y1);
        return Transparency.of(
                (found & SpritePixelRelease.HAS_TRANSPARENT) != 0,
                (found & SpritePixelRelease.HAS_TRANSLUCENT) != 0
        );
    }
}
