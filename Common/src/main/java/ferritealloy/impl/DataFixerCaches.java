package ferritealloy.impl;

import com.mojang.datafixers.DataFixer;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

public final class DataFixerCaches {
    private static final Logger LOGGER = LoggerFactory.getLogger(DataFixerCaches.class);

    public static final String IDLE_SECONDS_PROPERTY = "ferritealloy.dfuCacheIdleSeconds";
    public static final long DEFAULT_IDLE_SECONDS = 30;
    public static final long CHECK_SECONDS = 5;

    private static final AtomicInteger IN_FLIGHT = new AtomicInteger();
    private static volatile long lastActivityNanos = System.nanoTime();
    private static final AtomicBoolean CLEANER_STARTED = new AtomicBoolean();

    private static final LongAdder UPGRADES = new LongAdder();
    private static final LongAdder CLEARS = new LongAdder();
    private static final LongAdder ENTRIES_CLEARED = new LongAdder();
    private static final LongAdder UPGRADE_NANOS = new LongAdder();
    private static final LongAdder SLOW_UPGRADES = new LongAdder();
    private static final AtomicLong MAX_UPGRADE_NANOS = new AtomicLong();
    public static final long SLOW_UPGRADE_NANOS = TimeUnit.MILLISECONDS.toNanos(100);

    private DataFixerCaches() {
    }

    public record NamedCache(String name, ConcurrentMap<?, ?> map) {}

    private static final class Holder {
        @Nullable
        static final List<NamedCache> CACHES = findCaches(DataFixer.class.getClassLoader());
    }

    public static void upgradeStarted() {
        UPGRADES.increment();
        IN_FLIGHT.incrementAndGet();
        lastActivityNanos = System.nanoTime();
        startCleaner();
    }

    public static void upgradeFinished() {
        lastActivityNanos = System.nanoTime();
        IN_FLIGHT.decrementAndGet();
    }

    public static void recordUpgradeTime(long nanos) {
        UPGRADE_NANOS.add(nanos);
        if (nanos >= SLOW_UPGRADE_NANOS) {
            SLOW_UPGRADES.increment();
        }
        MAX_UPGRADE_NANOS.accumulateAndGet(nanos, Math::max);
    }

    public static boolean isIdle(int inFlight, long lastActivityNanos, long nowNanos, long idleNanos) {
        return inFlight <= 0 && nowNanos - lastActivityNanos >= idleNanos;
    }

    public static long idleSeconds() {
        return Math.max(1, Long.getLong(IDLE_SECONDS_PROPERTY, DEFAULT_IDLE_SECONDS));
    }

    @Nullable
    public static List<NamedCache> findCaches(ClassLoader loader) {
        String[][] fields = {
                {"com.mojang.datafixers.types.Type", "REWRITE_CACHE"},
                {"com.mojang.datafixers.functions.Fold", "HMAP_CACHE"},
                {"com.mojang.datafixers.functions.Fold", "HMAP_APPLY_CACHE"},
                {"com.mojang.datafixers.DSL$Instances", "TAGGED_CHOICE_TYPE_CACHE"},
        };
        List<NamedCache> result = new ArrayList<>();
        try {
            for (String[] entry : fields) {
                Class<?> owner = Class.forName(entry[0], true, loader);
                Field field = owner.getDeclaredField(entry[1]);
                if (!Modifier.isStatic(field.getModifiers())) {
                    throw new IllegalStateException(entry[1] + " is not static");
                }
                field.setAccessible(true);
                Object value = field.get(null);
                if (!(value instanceof ConcurrentMap<?, ?> map)) {
                    throw new IllegalStateException(entry[0] + "." + entry[1] + " is not a concurrent map: " +
                            (value == null ? null : value.getClass().getName()));
                }
                result.add(new NamedCache(owner.getSimpleName() + "." + entry[1], map));
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            LOGGER.warn("DataFixerUpper's caches are not what FerriteAlloy expects; clearIdleDataFixerCaches does" +
                    " nothing", e);
            return null;
        }
        return List.copyOf(result);
    }

    public static long cachedEntries() {
        List<NamedCache> caches = Holder.CACHES;
        if (caches == null) {
            return -1;
        }
        long total = 0;
        for (NamedCache cache : caches) {
            total += cache.map().size();
        }
        return total;
    }

    public static long clearAll() {
        List<NamedCache> caches = Holder.CACHES;
        if (caches == null) {
            return 0;
        }
        long cleared = 0;
        for (NamedCache cache : caches) {
            Map<?, ?> map = cache.map();
            cleared += map.size();
            map.clear();
        }
        CLEARS.increment();
        ENTRIES_CLEARED.add(cleared);
        if (cleared >= 10000) MemoryReclamation.released();
        return cleared;
    }

    private static void startCleaner() {
        if (CLEANER_STARTED.get() || !CLEANER_STARTED.compareAndSet(false, true)) {
            return;
        }
        if (Holder.CACHES == null) {
            return;
        }
        ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "FerriteAlloy DFU cache cleaner");
            thread.setDaemon(true);
            thread.setPriority(Thread.MIN_PRIORITY);
            return thread;
        });
        long idleNanos = TimeUnit.SECONDS.toNanos(idleSeconds());
        executor.scheduleWithFixedDelay(() -> {
            try {
                clearIfIdle(System.nanoTime(), idleNanos);
            } catch (Throwable t) {
                LOGGER.error("Clearing DataFixerUpper caches failed; not trying again", t);
                executor.shutdown();
            }
        }, CHECK_SECONDS, CHECK_SECONDS, TimeUnit.SECONDS);
        LOGGER.info("Clearing DataFixerUpper caches after {} s without data upgrades", idleSeconds());
    }

    static long clearIfIdle(long nowNanos, long idleNanos) {
        int inFlight = IN_FLIGHT.get();
        if (!isIdle(inFlight, lastActivityNanos, nowNanos, idleNanos) || cachedEntries() <= 0) {
            return 0;
        }
        long start = System.nanoTime();
        long cleared = clearAll();
        LOGGER.debug("Cleared {} idle DataFixerUpper cache entries in {} ms", cleared,
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
        return cleared;
    }

    public static long upgrades() {
        return UPGRADES.sum();
    }

    public static long clears() {
        return CLEARS.sum();
    }

    public static long entriesCleared() {
        return ENTRIES_CLEARED.sum();
    }

    public static long upgradeNanos() {
        return UPGRADE_NANOS.sum();
    }

    public static long slowUpgrades() {
        return SLOW_UPGRADES.sum();
    }

    public static long maxUpgradeNanos() {
        return MAX_UPGRADE_NANOS.get();
    }
}
