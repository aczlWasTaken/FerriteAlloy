package ferritealloy.impl;

import java.util.concurrent.atomic.LongAdder;

public final class LazyDataFixerTypes {
    private static final LongAdder DEFERRED = new LongAdder();
    private static final LongAdder BUILT = new LongAdder();
    private static final LongAdder OPTIMIZE_SKIPPED = new LongAdder();

    private LazyDataFixerTypes() {
    }

    public static void deferred() {
        DEFERRED.increment();
    }

    public static void built() {
        BUILT.increment();
    }

    public static void optimizeSkipped() {
        OPTIMIZE_SKIPPED.increment();
    }

    public static long deferredSchemas() {
        return DEFERRED.sum();
    }

    public static long builtSchemas() {
        return BUILT.sum();
    }

    public static long skippedOptimizations() {
        return OPTIMIZE_SKIPPED.sum();
    }
}
