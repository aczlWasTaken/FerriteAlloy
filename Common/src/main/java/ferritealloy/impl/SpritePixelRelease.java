package ferritealloy.impl;

import java.util.concurrent.atomic.LongAdder;

public final class SpritePixelRelease {
    public static final int HAS_TRANSPARENT = 1;
    public static final int HAS_TRANSLUCENT = 2;

    private static final LongAdder RELEASED = new LongAdder();
    private static final LongAdder RELEASED_BYTES = new LongAdder();
    private static final LongAdder MASK_BYTES = new LongAdder();
    private static final LongAdder KEPT_ANIMATED = new LongAdder();
    private static final LongAdder LATE_QUERIES = new LongAdder();
    private static final LongAdder RELEASE_NANOS = new LongAdder();

    private SpritePixelRelease() {
    }

    @FunctionalInterface
    public interface AlphaSource {
        int alpha(int x, int y);
    }

    public static long[] buildMask(int width, int height, AlphaSource source) {
        int pixels = width * height;
        long[] mask = new long[(2 * pixels + 63) >>> 6];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int alpha = source.alpha(x, y);
                int index = y * width + x;
                if (alpha == 0) {
                    set(mask, index);
                } else if (alpha != 255) {
                    set(mask, pixels + index);
                }
            }
        }
        return mask;
    }

    public static boolean isTransparent(long[] mask, int width, int height, int x, int y) {
        if (x < 0 || y < 0 || x >= width || y >= height) {
            throw new IllegalArgumentException(
                    String.format("(%s, %s) outside of image bounds (%s, %s)", x, y, width, height));
        }
        return mask != null && get(mask, y * width + x);
    }

    public static int transparency(long[] mask, int width, int height, int x0, int y0, int x1, int y1) {
        if (x0 < 0 || y0 < 0 || x1 > width || y1 > height) {
            throw new IllegalArgumentException(String.format(
                    "Out of bounds: start: (%s, %s) (size: %sx%s); size: %sx%s", x0, y0, x1, y1, width, height));
        }
        if (mask == null) {
            return 0;
        }
        int pixels = width * height;
        int result = 0;
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                int index = y * width + x;
                if (get(mask, index)) {
                    result |= HAS_TRANSPARENT;
                } else if (get(mask, pixels + index)) {
                    result |= HAS_TRANSLUCENT;
                }
                if (result == (HAS_TRANSPARENT | HAS_TRANSLUCENT)) {
                    return result;
                }
            }
        }
        return result;
    }

    public static long maskBytes(long[] mask) {
        return mask == null ? 0 : 16L + 8L * mask.length;
    }

    private static void set(long[] mask, int bit) {
        mask[bit >>> 6] |= 1L << bit;
    }

    private static boolean get(long[] mask, int bit) {
        return (mask[bit >>> 6] & (1L << bit)) != 0;
    }

    public static void released(long nativeBytes, long maskBytes) {
        RELEASED.increment();
        RELEASED_BYTES.add(nativeBytes);
        MASK_BYTES.add(maskBytes);
    }

    public static void recordKeptAnimated() {
        KEPT_ANIMATED.increment();
    }

    public static void lateQuery() {
        LATE_QUERIES.increment();
    }

    public static void releaseTime(long nanos) {
        RELEASE_NANOS.add(nanos);
    }

    public static long releaseNanos() {
        return RELEASE_NANOS.sum();
    }

    public static long released() {
        return RELEASED.sum();
    }

    public static long releasedBytes() {
        return RELEASED_BYTES.sum();
    }

    public static long maskBytes() {
        return MASK_BYTES.sum();
    }

    public static long keptAnimated() {
        return KEPT_ANIMATED.sum();
    }

    public static long lateQueries() {
        return LATE_QUERIES.sum();
    }
}
