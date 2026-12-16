package ferritealloy.impl;

import com.mojang.blaze3d.font.UnbakedGlyph;
import net.minecraft.client.gui.font.CodepointMap;
import net.minecraft.client.gui.font.providers.UnihexProvider;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

public class PackedUnihexGlyphsTest {
    private static final String P = UnihexProvider.class.getName();

    private static Object vanilla(String recordName, Class<?>[] types, Object... args) throws Exception {
        Constructor<?> c = Class.forName(P + "$" + recordName).getDeclaredConstructor(types);
        c.setAccessible(true);
        return c.newInstance(args);
    }

    private static Object glyph(Object lineData, int left, int right) throws Exception {
        return vanilla("Glyph", new Class<?>[]{UnihexProvider.LineData.class, int.class, int.class}, lineData, left, right);
    }

    private static Object bytes(byte[] rows) throws Exception {
        return vanilla("ByteContents", new Class<?>[]{byte[].class}, (Object) rows);
    }

    private static Object shorts(short[] rows) throws Exception {
        return vanilla("ShortContents", new Class<?>[]{short[].class}, (Object) rows);
    }

    private static Object ints(int[] rows, int width) throws Exception {
        return vanilla("IntContents", new Class<?>[]{int[].class, int.class}, rows, width);
    }

    private static Object call(Object target, String method) throws Exception {
        Method m = target.getClass().getDeclaredMethod(method);
        m.setAccessible(true);
        return m.invoke(target);
    }

    private static void assertSameGlyph(Object expected, Object actual) throws Exception {
        assertNotNull(actual);
        assertEquals(expected.getClass(), actual.getClass(), "must be a vanilla Glyph");
        assertEquals(call(expected, "left"), call(actual, "left"));
        assertEquals(call(expected, "right"), call(actual, "right"));
        assertEquals(call(expected, "width"), call(actual, "width"));
        UnihexProvider.LineData a = (UnihexProvider.LineData) call(expected, "contents");
        UnihexProvider.LineData b = (UnihexProvider.LineData) call(actual, "contents");
        assertEquals(a.bitWidth(), b.bitWidth());
        for (int i = 0; i < PackedUnihexGlyphs.ROWS; i++) {
            assertEquals(a.line(i), b.line(i), "row " + i);
        }
        assertEquals(a.mask(), b.mask());
        assertEquals(a.calculateWidth(), b.calculateWidth());
    }

    @Test
    public void packedGlyphsMatchVanillaForAllRowWidths() throws Exception {
        Random random = new Random(42);
        CodepointMap<Object> map = new CodepointMap<>(Object[]::new, Object[][]::new);
        int cp = 0x20;
        for (int i = 0; i < 2000; i++, cp += 1 + random.nextInt(40)) {
            Object data;
            switch (i % 4) {
                case 0 -> {
                    byte[] rows = new byte[16];
                    random.nextBytes(rows);
                    data = bytes(rows);
                }
                case 1 -> {
                    short[] rows = new short[16];
                    for (int r = 0; r < 16; r++) rows[r] = (short) random.nextInt();
                    data = shorts(rows);
                }
                case 2 -> {
                    int[] rows = new int[16];
                    for (int r = 0; r < 16; r++) rows[r] = random.nextInt() & 0xFFFFFF00;
                    data = ints(rows, 24);
                }
                default -> {
                    int[] rows = new int[16];
                    for (int r = 0; r < 16; r++) rows[r] = random.nextInt();
                    data = ints(rows, 32);
                }
            }
            map.put(cp, glyph(data, random.nextInt(8), 8 + random.nextInt(24)));
        }
        map.put(0x1F600, glyph(shorts(new short[16]), 0, 15));

        PackedUnihexGlyphs packed = PackedUnihexGlyphs.pack(map);
        assertNotNull(packed, "verification must pass");
        map.forEach((c, original) -> {
            try {
                assertSameGlyph(original, packed.get(c));
            } catch (Exception e) {
                throw new AssertionError("U+" + Integer.toHexString(c), e);
            }
        });
        assertEquals(map.keySet(), packed.supportedCodepoints());
        assertNull(packed.get(0x10FFFF));
        assertNull(packed.get(0x1F));
        assertEquals(0, packed.unpackedCount());
    }

    @Test
    public void identicalBitmapsAreStoredOnce() throws Exception {
        CodepointMap<Object> map = new CodepointMap<>(Object[]::new, Object[][]::new);
        short[] rows = new short[16];
        rows[3] = 0x7FF0;
        for (int cp = 0x4E00; cp < 0x4E00 + 500; cp++) {
            map.put(cp, glyph(shorts(rows.clone()), 1, 14));
        }
        PackedUnihexGlyphs packed = PackedUnihexGlyphs.pack(map);
        assertNotNull(packed);
        assertEquals(500, packed.packedCount());
        assertEquals(1, packed.distinctBitmaps());
        assertSameGlyph(map.get(0x4E00 + 123), packed.get(0x4E00 + 123));
    }

    @Test
    public void unknownGlyphsAreKeptUnchanged() throws Exception {
        CodepointMap<Object> map = new CodepointMap<>(Object[]::new, Object[][]::new);
        UnbakedGlyph foreign = new UnbakedGlyph() {
            @Override
            public com.mojang.blaze3d.font.GlyphInfo info() {
                return null;
            }

            @Override
            public net.minecraft.client.gui.font.glyphs.BakedGlyph bake(UnbakedGlyph.Stitcher stitcher) {
                return null;
            }
        };
        map.put(0x41, foreign);
        Object wide = glyph(shorts(new short[16]), 0, 100);
        map.put(0x42, wide);
        map.put(0x43, glyph(bytes(new byte[16]), 0, 7));

        PackedUnihexGlyphs packed = PackedUnihexGlyphs.pack(map);
        assertNotNull(packed);
        assertSame(foreign, packed.get(0x41));
        assertSame(wide, packed.get(0x42));
        assertEquals(1, packed.packedCount());
        assertEquals(2, packed.unpackedCount());
        assertEquals(map.keySet(), packed.supportedCodepoints());
    }
}
