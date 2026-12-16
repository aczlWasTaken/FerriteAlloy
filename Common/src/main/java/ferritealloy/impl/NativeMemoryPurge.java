package ferritealloy.impl;

import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.jemalloc.JEmalloc;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.LongAdder;

public final class NativeMemoryPurge {
    private static final Logger LOGGER = LoggerFactory.getLogger("ferritealloy");
    private static final LongAdder PURGES = new LongAdder();
    private static final LongAdder PURGE_NANOS = new LongAdder();
    private static volatile boolean loggedUnavailable;

    private NativeMemoryPurge() {
    }

    public static boolean available() {
        return MemoryUtil.getAllocator().getClass().getName().contains("JEmalloc");
    }

    public static boolean purge() {
        if (!available()) {
            logUnavailableOnce("LWJGL allocates with " + MemoryUtil.getAllocator().getClass().getName() +
                    ", not jemalloc");
            return false;
        }
        long start = System.nanoTime();
        int error = JEmalloc.je_mallctl("arena." + JEmalloc.MALLCTL_ARENAS_ALL + ".purge", null, null, null);
        long nanos = System.nanoTime() - start;
        if (error != 0) {
            logUnavailableOnce("jemalloc refused to purge (error " + error + ")");
            return false;
        }
        PURGES.increment();
        PURGE_NANOS.add(nanos);
        LOGGER.debug("Gave jemalloc's unused pages back to the system in {} ms", TimeUnit.NANOSECONDS.toMillis(nanos));
        return true;
    }

    private static void logUnavailableOnce(String why) {
        if (!loggedUnavailable) {
            loggedUnavailable = true;
            LOGGER.info("purgeNativeMemoryAfterLoad does nothing: {}", why);
        }
    }

    public static long purges() {
        return PURGES.sum();
    }

    public static long purgeNanos() {
        return PURGE_NANOS.sum();
    }
}
