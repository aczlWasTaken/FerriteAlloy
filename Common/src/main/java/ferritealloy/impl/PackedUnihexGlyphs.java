package ferritealloy.impl;

import com.mojang.blaze3d.font.UnbakedGlyph;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.client.gui.font.CodepointMap;
import net.minecraft.client.gui.font.providers.UnihexProvider;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class PackedUnihexGlyphs {
    private static final Logger LOGGER = LoggerFactory.getLogger("ferritealloy");
    public static final int ROWS = 16;

    private static final int KIND_8 = 0, KIND_16 = 1, KIND_WIDE = 2;

    private static final MethodHandle GLYPH_NEW;
    private static final MethodHandle GLYPH_CONTENTS;
    private static final MethodHandle GLYPH_LEFT;
    private static final MethodHandle GLYPH_RIGHT;
    private static final Class<?> GLYPH_CLASS;

    static {
        try {
            GLYPH_CLASS = Class.forName(
                    UnihexProvider.class.getName() + "$Glyph", false, UnihexProvider.class.getClassLoader()
            );
            MethodHandles.Lookup lookup = MethodHandles.privateLookupIn(GLYPH_CLASS, MethodHandles.lookup());
            GLYPH_NEW = lookup.findConstructor(
                    GLYPH_CLASS, MethodType.methodType(void.class, UnihexProvider.LineData.class, int.class, int.class)
            ).asType(MethodType.methodType(Object.class, UnihexProvider.LineData.class, int.class, int.class));
            GLYPH_CONTENTS = lookup.findVirtual(
                    GLYPH_CLASS, "contents", MethodType.methodType(UnihexProvider.LineData.class)
            ).asType(MethodType.methodType(UnihexProvider.LineData.class, Object.class));
            GLYPH_LEFT = lookup.findVirtual(GLYPH_CLASS, "left", MethodType.methodType(int.class))
                    .asType(MethodType.methodType(int.class, Object.class));
            GLYPH_RIGHT = lookup.findVirtual(GLYPH_CLASS, "right", MethodType.methodType(int.class))
                    .asType(MethodType.methodType(int.class, Object.class));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("FerriteAlloy: unexpected UnihexProvider$Glyph layout", e);
        }
    }

    private final int[] codepoints;
    private final int[] offsets;
    private final short[] meta;
    private final byte[] rows8;
    private final short[] rows16;
    private final int[] rowsWide;
    private final Int2ObjectOpenHashMap<Object> unpacked;

    private PackedUnihexGlyphs(
            int[] codepoints, int[] offsets, short[] meta, byte[] rows8, short[] rows16, int[] rowsWide,
            Int2ObjectOpenHashMap<Object> unpacked
    ) {
        this.codepoints = codepoints;
        this.offsets = offsets;
        this.meta = meta;
        this.rows8 = rows8;
        this.rows16 = rows16;
        this.rowsWide = rowsWide;
        this.unpacked = unpacked;
    }

    @Nullable
    public static PackedUnihexGlyphs pack(CodepointMap<?> glyphs) {
        long startNanos = System.nanoTime();
        record Entry(int codepoint, Object glyph) {}
        List<Entry> entries = new ArrayList<>();
        glyphs.forEach((cp, glyph) -> entries.add(new Entry(cp, glyph)));
        entries.sort((a, b) -> Integer.compare(a.codepoint, b.codepoint));

        int n = entries.size();
        int[] codepoints = new int[n];
        int[] offsets = new int[n];
        short[] meta = new short[n];
        Int2ObjectOpenHashMap<Object> unpacked = new Int2ObjectOpenHashMap<>();
        RowPool pool8 = new RowPool(), pool16 = new RowPool(), poolWide = new RowPool();
        int packed = 0;
        int[] rows = new int[ROWS];
        for (Entry e : entries) {
            Object glyph = e.glyph;
            if (glyph == null || !GLYPH_CLASS.isInstance(glyph)) {
                unpacked.put(e.codepoint, glyph);
                continue;
            }
            UnihexProvider.LineData data;
            int left, right;
            try {
                data = (UnihexProvider.LineData) GLYPH_CONTENTS.invokeExact(glyph);
                left = (int) GLYPH_LEFT.invokeExact(glyph);
                right = (int) GLYPH_RIGHT.invokeExact(glyph);
            } catch (Throwable t) {
                throw new IllegalStateException(t);
            }
            int width = data.bitWidth();
            int kind = switch (width) {
                case 8 -> KIND_8;
                case 16 -> KIND_16;
                case 24, 32 -> KIND_WIDE;
                default -> -1;
            };
            if (kind < 0 || left < 0 || left > 63 || right < 0 || right > 63) {
                unpacked.put(e.codepoint, glyph);
                continue;
            }
            int shift = 32 - width;
            boolean lossless = true;
            for (int i = 0; i < ROWS; i++) {
                int line = data.line(i);
                rows[i] = kind == KIND_WIDE ? line : line >>> shift;
                if (kind != KIND_WIDE && (line & ((1 << shift) - 1)) != 0) lossless = false;
            }
            if (!lossless) {
                unpacked.put(e.codepoint, glyph);
                continue;
            }
            int offset = switch (kind) {
                case KIND_8 -> pool8.add(rows);
                case KIND_16 -> pool16.add(rows);
                default -> poolWide.add(rows);
            };
            codepoints[packed] = e.codepoint;
            offsets[packed] = offset;
            meta[packed] = (short) (left | (right << 6) | (kind << 12) | (width == 24 ? 1 << 14 : 0));
            packed++;
        }
        unpacked.trim();
        PackedUnihexGlyphs result = new PackedUnihexGlyphs(
                Arrays.copyOf(codepoints, packed), Arrays.copyOf(offsets, packed), Arrays.copyOf(meta, packed),
                pool8.toBytes(), pool16.toShorts(), poolWide.toInts(), unpacked
        );
        for (Entry e : entries) {
            if (!result.matches(e.codepoint, e.glyph)) {
                LOGGER.error(
                        "FerriteAlloy: packed unifont glyph U+{} does not match the original, keeping vanilla storage",
                        Integer.toHexString(e.codepoint).toUpperCase()
                );
                return null;
            }
        }
        LOGGER.info(
                "Packed {} unifont glyphs ({} distinct bitmaps, {} kept unpacked) in {} ms",
                packed, pool8.distinct() + pool16.distinct() + poolWide.distinct(), unpacked.size(),
                (System.nanoTime() - startNanos) / 1_000_000
        );
        return result;
    }

    boolean matches(int codepoint, Object original) {
        Object copy = get(codepoint);
        if (copy == original) return true;
        if (copy == null || original == null || !GLYPH_CLASS.isInstance(copy) || !GLYPH_CLASS.isInstance(original)) {
            return false;
        }
        try {
            if ((int) GLYPH_LEFT.invokeExact(copy) != (int) GLYPH_LEFT.invokeExact(original)) return false;
            if ((int) GLYPH_RIGHT.invokeExact(copy) != (int) GLYPH_RIGHT.invokeExact(original)) return false;
            UnihexProvider.LineData a = (UnihexProvider.LineData) GLYPH_CONTENTS.invokeExact(copy);
            UnihexProvider.LineData b = (UnihexProvider.LineData) GLYPH_CONTENTS.invokeExact(original);
            if (a.bitWidth() != b.bitWidth()) return false;
            for (int i = 0; i < ROWS; i++) {
                if (a.line(i) != b.line(i)) return false;
            }
            return true;
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    @Nullable
    public UnbakedGlyph get(int codepoint) {
        int index = Arrays.binarySearch(codepoints, codepoint);
        if (index < 0) {
            return (UnbakedGlyph) unpacked.get(codepoint);
        }
        int m = meta[index];
        int left = m & 63;
        int right = (m >>> 6) & 63;
        int kind = (m >>> 12) & 3;
        UnihexProvider.LineData data = switch (kind) {
            case KIND_8 -> new Rows8(rows8, offsets[index]);
            case KIND_16 -> new Rows16(rows16, offsets[index]);
            default -> new RowsWide(rowsWide, offsets[index], (m & (1 << 14)) != 0 ? 24 : 32);
        };
        try {
            return (UnbakedGlyph) (Object) GLYPH_NEW.invokeExact(data, left, right);
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    public IntSet supportedCodepoints() {
        IntOpenHashSet result = new IntOpenHashSet(codepoints.length + unpacked.size());
        for (int cp : codepoints) result.add(cp);
        result.addAll(unpacked.keySet());
        return result;
    }

    public int packedCount() {
        return codepoints.length;
    }

    public int unpackedCount() {
        return unpacked.size();
    }

    public int distinctBitmaps() {
        return (rows8.length + rows16.length + rowsWide.length) / ROWS;
    }

    record Rows8(byte[] rows, int offset) implements UnihexProvider.LineData {
        @Override
        public int line(int i) {
            return rows[offset + i] << 24;
        }

        @Override
        public int bitWidth() {
            return 8;
        }
    }

    record Rows16(short[] rows, int offset) implements UnihexProvider.LineData {
        @Override
        public int line(int i) {
            return rows[offset + i] << 16;
        }

        @Override
        public int bitWidth() {
            return 16;
        }
    }

    record RowsWide(int[] rows, int offset, int bitWidth) implements UnihexProvider.LineData {
        @Override
        public int line(int i) {
            return rows[offset + i];
        }
    }

    private static final class RowPool {
        private final Map<RowsKey, Integer> index = new HashMap<>();
        private int[] data = new int[ROWS * 64];
        private int size;

        int add(int[] rows) {
            RowsKey key = new RowsKey(rows.clone());
            Integer existing = index.get(key);
            if (existing != null) return existing;
            if (size + ROWS > data.length) data = Arrays.copyOf(data, data.length * 2);
            System.arraycopy(rows, 0, data, size, ROWS);
            int offset = size;
            size += ROWS;
            index.put(key, offset);
            return offset;
        }

        int distinct() {
            return size / ROWS;
        }

        byte[] toBytes() {
            byte[] out = new byte[size];
            for (int i = 0; i < size; i++) out[i] = (byte) data[i];
            return out;
        }

        short[] toShorts() {
            short[] out = new short[size];
            for (int i = 0; i < size; i++) out[i] = (short) data[i];
            return out;
        }

        int[] toInts() {
            return Arrays.copyOf(data, size);
        }
    }

    private record RowsKey(int[] rows) {
        @Override
        public boolean equals(Object o) {
            return o instanceof RowsKey other && Arrays.equals(rows, other.rows);
        }

        @Override
        public int hashCode() {
            return Arrays.hashCode(rows);
        }
    }
}
