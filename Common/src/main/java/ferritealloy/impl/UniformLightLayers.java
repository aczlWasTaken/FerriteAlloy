package ferritealloy.impl;

import java.util.Arrays;
import java.util.concurrent.atomic.LongAdder;

public final class UniformLightLayers {
    public static final int LAYER_BYTES = 2048;

    private static final byte[][] TEMPLATES = new byte[16][];
    private static final LongAdder CHECKED = new LongAdder();
    private static final LongAdder COLLAPSED = new LongAdder();

    private UniformLightLayers() {}

    public static int uniformNonZeroValue(byte[] data) {
        CHECKED.increment();
        int value = uniformNonZeroValueUncounted(data);
        if (value > 0) {
            COLLAPSED.increment();
        }
        return value;
    }

    public static int uniformNonZeroValueUncounted(byte[] data) {
        if (data.length != LAYER_BYTES) {
            return -1;
        }
        byte first = data[0];
        int value = first & 0xF;
        if (value == 0 || ((first >> 4) & 0xF) != value || data[LAYER_BYTES - 1] != first) {
            return -1;
        }
        if (Arrays.mismatch(data, template(value)) >= 0) {
            return -1;
        }
        return value;
    }

    private static byte[] template(int value) {
        byte[] template = TEMPLATES[value];
        if (template == null) {
            template = new byte[LAYER_BYTES];
            Arrays.fill(template, (byte) (value | (value << 4)));
            TEMPLATES[value] = template;
        }
        return template;
    }

    public static long checked() {
        return CHECKED.sum();
    }

    public static long collapsed() {
        return COLLAPSED.sum();
    }
}
