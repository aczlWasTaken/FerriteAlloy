package ferritealloy.impl;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.Transparency;
import net.minecraft.util.ARGB;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

public class SpritePixelReleaseTest {
    private static final int[] ALPHAS = {0, 0, 1, 128, 254, 255, 255, 255};

    private static NativeImage randomImage(Random random, int width, int height, int[] alphas) {
        NativeImage image = new NativeImage(NativeImage.Format.RGBA, width, height, false);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int alpha = alphas[random.nextInt(alphas.length)];
                image.setPixel(x, y, ARGB.color(alpha, random.nextInt(256), random.nextInt(256), random.nextInt(256)));
            }
        }
        return image;
    }

    private static long[] maskOf(NativeImage image) {
        return SpritePixelRelease.buildMask(image.getWidth(), image.getHeight(),
                (x, y) -> ARGB.alpha(image.getPixel(x, y)));
    }

    private static Transparency fromBits(int bits) {
        return Transparency.of((bits & SpritePixelRelease.HAS_TRANSPARENT) != 0,
                (bits & SpritePixelRelease.HAS_TRANSLUCENT) != 0);
    }

    @Test
    void pixelsMatchVanilla() {
        Random random = new Random(1);
        for (int[] size : new int[][]{{16, 16}, {1, 1}, {7, 3}, {32, 64}, {64, 32}}) {
            try (NativeImage image = randomImage(random, size[0], size[1], ALPHAS)) {
                long[] mask = maskOf(image);
                for (int y = 0; y < image.getHeight(); y++) {
                    for (int x = 0; x < image.getWidth(); x++) {
                        boolean vanilla = ARGB.alpha(image.getPixel(x, y)) == 0;
                        assertEquals(vanilla, SpritePixelRelease.isTransparent(mask, size[0], size[1], x, y),
                                "pixel " + x + "," + y + " of " + size[0] + "x" + size[1]);
                    }
                }
            }
        }
    }

    @Test
    void rectanglesMatchVanilla() {
        Random random = new Random(2);
        for (int[] alphas : new int[][]{ALPHAS, {255}, {0, 255}, {128, 255}, {0}}) {
            try (NativeImage image = randomImage(random, 16, 16, alphas)) {
                long[] mask = maskOf(image);
                for (int i = 0; i < 2000; i++) {
                    int x0 = random.nextInt(17), x1 = random.nextInt(17);
                    int y0 = random.nextInt(17), y1 = random.nextInt(17);
                    int left = Math.min(x0, x1), right = Math.max(x0, x1);
                    int top = Math.min(y0, y1), bottom = Math.max(y0, y1);
                    assertEquals(image.computeTransparency(left, top, right, bottom),
                            fromBits(SpritePixelRelease.transparency(mask, 16, 16, left, top, right, bottom)),
                            "rect " + left + "," + top + " - " + right + "," + bottom);
                }
                assertEquals(image.computeTransparency(0, 0, 16, 16),
                        fromBits(SpritePixelRelease.transparency(mask, 16, 16, 0, 0, 16, 16)));
            }
        }
    }

    @Test
    void opaqueSpriteNeedsNoMask() {
        assertFalse(SpritePixelRelease.isTransparent(null, 16, 16, 3, 4));
        assertEquals(0, SpritePixelRelease.transparency(null, 16, 16, 0, 0, 16, 16));
        assertEquals(0, SpritePixelRelease.maskBytes(null));
    }

    @Test
    void outOfBoundsThrowsLikeVanilla() {
        long[] mask = SpritePixelRelease.buildMask(16, 16, (x, y) -> 0);
        assertThrows(IllegalArgumentException.class, () -> SpritePixelRelease.isTransparent(mask, 16, 16, 16, 0));
        assertThrows(IllegalArgumentException.class, () -> SpritePixelRelease.isTransparent(null, 16, 16, -1, 0));
        assertThrows(IllegalArgumentException.class,
                () -> SpritePixelRelease.transparency(mask, 16, 16, 0, 0, 17, 16));
        assertThrows(IllegalArgumentException.class,
                () -> SpritePixelRelease.transparency(null, 16, 16, -1, 0, 16, 16));
    }

    @Test
    void maskIsSmall() {
        long[] mask = SpritePixelRelease.buildMask(16, 16, (x, y) -> 0);
        assertEquals(8, mask.length);
        assertEquals(80, SpritePixelRelease.maskBytes(mask));
    }
}
