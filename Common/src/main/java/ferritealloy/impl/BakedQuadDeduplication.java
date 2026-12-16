package ferritealloy.impl;

import java.util.concurrent.atomic.LongAdder;

public final class BakedQuadDeduplication {
    private static final LongAdder HITS = new LongAdder();
    private static final LongAdder MISSES = new LongAdder();

    private BakedQuadDeduplication() {}

    public static void record(boolean shared) {
        (shared ? HITS : MISSES).increment();
    }

    public static long hits() {
        return HITS.sum();
    }

    public static long misses() {
        return MISSES.sum();
    }
}
