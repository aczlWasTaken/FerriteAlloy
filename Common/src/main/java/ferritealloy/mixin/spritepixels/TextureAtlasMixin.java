package ferritealloy.mixin.spritepixels;

import ferritealloy.ducks.SpritePixelOwner;
import ferritealloy.impl.SpritePixelRelease;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Locale;

@Mixin(TextureAtlas.class)
public class TextureAtlasMixin {
    @Unique
    private static final Logger ferritealloy$LOGGER = LoggerFactory.getLogger("ferritealloy");

    @Shadow
    private List<TextureAtlasSprite> sprites;
    @Shadow
    @Final
    private Identifier location;

    @Inject(method = "upload", at = @At("TAIL"))
    private void ferritealloy$releaseSpritePixels(SpriteLoader.Preparations preparations, CallbackInfo ci) {
        long start = System.nanoTime();
        int released = 0;
        int animated = 0;
        long freed = 0;
        for (TextureAtlasSprite sprite : sprites) {
            if (sprite.contents().isAnimated()) {
                animated++;
                SpritePixelRelease.recordKeptAnimated();
                continue;
            }
            long bytes = ((SpritePixelOwner) sprite.contents()).ferritealloy$releasePixels();
            if (bytes > 0) {
                released++;
                freed += bytes;
            }
        }
        SpritePixelRelease.releaseTime(System.nanoTime() - start);
        ferritealloy$LOGGER.debug(
                "Atlas {}: freed the pixels of {} sprites ({} MB), kept {} animated",
                location, released, String.format(Locale.ROOT, "%.2f", freed / 1048576.0), animated
        );
    }
}
