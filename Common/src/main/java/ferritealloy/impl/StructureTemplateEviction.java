package ferritealloy.impl;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

public final class StructureTemplateEviction<K, T> {
    public static final int IDLE_SECONDS = Math.max(1, Integer.getInteger("ferritealloy.templateEviction.idleSeconds", 300));
    public static final int SWEEP_INTERVAL_SECONDS = Math.max(1, Math.min(10, IDLE_SECONDS / 3));

    private static final long ORIGIN = System.nanoTime();
    private static volatile int clock = 1;

    private static final LongAdder REQUESTS = new LongAdder();
    private static final LongAdder LOADS = new LongAdder();
    private static final LongAdder EVICTIONS = new LongAdder();
    private static final LongAdder RESURRECTIONS = new LongAdder();
    private static final LongAdder RELOADS = new LongAdder();
    private static final LongAdder PINS = new LongAdder();
    private static final LongAdder SWEEPS = new LongAdder();

    public interface Tracked {
        int ferritealloy$lastUse();

        void ferritealloy$setLastUse(int now);

        boolean ferritealloy$isPinned();

        void ferritealloy$pin();
    }

    public interface Holder {
        void ferritealloy$tickEviction(int now);

        Snapshot ferritealloy$evictionSnapshot();
    }

    public record Snapshot(int cached, int pinned, int evictedHeld, int evictedCollected) {}

    private final ConcurrentHashMap<K, WeakReference<T>> evicted = new ConcurrentHashMap<>();
    private int lastSweep;

    public static int advanceClock() {
        int now = 1 + (int) ((System.nanoTime() - ORIGIN) / 1_000_000_000L);
        if (now != clock) {
            clock = now;
        }
        return now;
    }

    public static int clock() {
        return clock;
    }

    public static void markUsed(Object template) {
        if (template instanceof Tracked tracked) {
            REQUESTS.increment();
            int now = clock;
            if (tracked.ferritealloy$lastUse() != now) {
                tracked.ferritealloy$setLastUse(now);
            }
        }
    }

    public static void pin(Object template) {
        if (template instanceof Tracked tracked && !tracked.ferritealloy$isPinned()) {
            tracked.ferritealloy$pin();
            PINS.increment();
        }
    }

    public static void pinCreated(Object cachedValue) {
        if (cachedValue instanceof Optional<?> optional && optional.isPresent()) {
            pin(optional.get());
        }
    }

    public static void onLoad(Object template) {
        if (template instanceof Tracked tracked && tracked.ferritealloy$lastUse() != 0) {
            pin(template);
        }
    }

    public static void countLoad() {
        LOADS.increment();
    }

    public void tick(Map<K, Optional<T>> cache, int now) {
        if (lastSweep == 0) {
            lastSweep = now;
        } else if (now - lastSweep >= SWEEP_INTERVAL_SECONDS) {
            lastSweep = now;
            sweep(cache, now, IDLE_SECONDS);
        }
    }

    public int sweep(Map<K, Optional<T>> cache, int now, int idleSeconds) {
        int count = 0;
        for (Map.Entry<K, Optional<T>> entry : cache.entrySet()) {
            Optional<T> value = entry.getValue();
            if (value == null || value.isEmpty() || !(value.get() instanceof Tracked tracked)) {
                continue;
            }
            if (tracked.ferritealloy$isPinned() || now - tracked.ferritealloy$lastUse() < idleSeconds) {
                continue;
            }
            K key = entry.getKey();
            WeakReference<T> ref = new WeakReference<>(value.get());
            evicted.put(key, ref);
            if (!cache.remove(key, value)) {
                evicted.remove(key, ref);
                continue;
            }
            if (tracked.ferritealloy$isPinned()) {
                cache.putIfAbsent(key, value);
                evicted.remove(key, ref);
                continue;
            }
            count++;
        }
        EVICTIONS.add(count);
        if (count >= 256) MemoryReclamation.released();
        SWEEPS.increment();
        return count;
    }

    public T resurrect(K key) {
        WeakReference<T> ref = evicted.remove(key);
        if (ref == null) {
            return null;
        }
        T template = ref.get();
        if (template == null) {
            RELOADS.increment();
            return null;
        }
        RESURRECTIONS.increment();
        return template;
    }

    public void forget(K key) {
        evicted.remove(key);
    }

    public void clear() {
        evicted.clear();
    }

    public Snapshot snapshot(Map<K, Optional<T>> cache) {
        int cached = 0;
        int pinned = 0;
        for (Optional<T> value : cache.values()) {
            if (value != null && value.isPresent()) {
                cached++;
                if (value.get() instanceof Tracked tracked && tracked.ferritealloy$isPinned()) {
                    pinned++;
                }
            }
        }
        int held = 0;
        int collected = 0;
        for (WeakReference<T> ref : evicted.values()) {
            if (ref.get() != null) {
                held++;
            } else {
                collected++;
            }
        }
        return new Snapshot(cached, pinned, held, collected);
    }

    public static long requests() {
        return REQUESTS.sum();
    }

    public static long loads() {
        return LOADS.sum();
    }

    public static long evictions() {
        return EVICTIONS.sum();
    }

    public static long resurrections() {
        return RESURRECTIONS.sum();
    }

    public static long reloads() {
        return RELOADS.sum();
    }

    public static long pins() {
        return PINS.sum();
    }

    public static long sweeps() {
        return SWEEPS.sum();
    }
}
