package ferritealloy.impl;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.AbstractMap;
import java.util.AbstractSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.BiFunction;

public final class LazyBlockStateModels<K, U, V> extends AbstractMap<K, V> {
    private static final Logger LOGGER = LoggerFactory.getLogger("ferritealloy");
    private static final Object FAILED = new Object();
    private static final LongAdder DEFERRED = new LongAdder();
    private static final LongAdder BAKED = new LongAdder();
    private static final LongAdder BAKED_AFTER_LOADING = new LongAdder();
    private static final LongAdder FAILED_BAKES = new LongAdder();

    private final Map<K, U> unbaked;
    private final BiFunction<K, U, V> bake;
    private final ConcurrentHashMap<Object, Object> baked = new ConcurrentHashMap<>();
    private final Runnable onLoaded;
    private final AtomicBoolean loaded = new AtomicBoolean();
    private final EntrySet entrySet = new EntrySet();

    LazyBlockStateModels(Map<K, U> unbaked, BiFunction<K, U, V> bake, Runnable onLoaded) {
        this.unbaked = unbaked;
        this.bake = bake;
        this.onLoaded = onLoaded;
        DEFERRED.add(unbaked.size());
    }

    public static <K, U> Pending<K, U> pending(Map<K, U> unbaked, Runnable onLoaded) {
        return new Pending<>(unbaked, onLoaded);
    }

    public static final class Pending<K, U> extends AbstractMap<K, U> {
        private final Map<K, U> unbaked;
        private final Runnable onLoaded;

        private Pending(Map<K, U> unbaked, Runnable onLoaded) {
            this.unbaked = unbaked;
            this.onLoaded = onLoaded;
        }

        public <V> LazyBlockStateModels<K, U, V> bakeLazily(BiFunction<K, U, V> bake) {
            return new LazyBlockStateModels<>(unbaked, bake, onLoaded);
        }

        @Override
        public Set<Entry<K, U>> entrySet() {
            return unbaked.entrySet();
        }

        @Override
        public int size() {
            return unbaked.size();
        }

        @Override
        public U get(Object key) {
            return unbaked.get(key);
        }

        @Override
        public boolean containsKey(Object key) {
            return unbaked.containsKey(key);
        }
    }

    public boolean hasModel(Object key) {
        return key != null && (unbaked.containsKey(key) || baked.containsKey(key));
    }

    public void finishLoading() {
        if (loaded.compareAndSet(false, true)) {
            onLoaded.run();
        }
    }

    public boolean isLoaded() {
        return loaded.get();
    }

    @Override
    @SuppressWarnings("unchecked")
    public V get(Object key) {
        if (key == null) {
            return null;
        }
        Object value = baked.get(key);
        if (value == null) {
            U definition = unbaked.get(key);
            if (definition == null) {
                return null;
            }
            V result;
            try {
                result = bake.apply((K) key, definition);
            } catch (RuntimeException e) {
                LOGGER.warn("Unable to bake model: '{}'", key, e);
                result = null;
            }
            Object stored = result == null ? FAILED : result;
            Object previous = baked.putIfAbsent(key, stored);
            if (previous == null) {
                if (result == null) {
                    FAILED_BAKES.increment();
                } else {
                    BAKED.increment();
                    if (loaded.get()) {
                        BAKED_AFTER_LOADING.increment();
                    }
                }
                value = stored;
            } else {
                value = previous;
            }
        }
        return value == FAILED ? null : (V) value;
    }

    @Override
    public V getOrDefault(Object key, V defaultValue) {
        V value = get(key);
        return value != null ? value : defaultValue;
    }

    @Override
    public boolean containsKey(Object key) {
        return hasModel(key);
    }

    @Override
    public V put(K key, V value) {
        Object previous = baked.put(key, value);
        return previous == null || previous == FAILED ? null : unchecked(previous);
    }

    @Override
    public V remove(Object key) {
        Object previous = key == null ? null : baked.remove(key);
        return previous == null || previous == FAILED ? null : unchecked(previous);
    }

    @Override
    public void clear() {
        baked.clear();
    }

    @Override
    public Set<Entry<K, V>> entrySet() {
        return entrySet;
    }

    public int definitions() {
        return unbaked.size();
    }

    public int bakedCount() {
        return baked.size();
    }

    @SuppressWarnings("unchecked")
    private static <T> T unchecked(Object value) {
        return (T) value;
    }

    private final class EntrySet extends AbstractSet<Entry<K, V>> {
        @Override
        public Iterator<Entry<K, V>> iterator() {
            Iterator<Entry<Object, Object>> entries = baked.entrySet().stream()
                    .filter(e -> e.getValue() != FAILED)
                    .iterator();
            return new Iterator<>() {
                @Override
                public boolean hasNext() {
                    return entries.hasNext();
                }

                @Override
                public Entry<K, V> next() {
                    Entry<Object, Object> e = entries.next();
                    return new SimpleImmutableEntry<>(unchecked(e.getKey()), unchecked(e.getValue()));
                }
            };
        }

        @Override
        public int size() {
            int failed = 0;
            for (Object value : baked.values()) {
                if (value == FAILED) {
                    failed++;
                }
            }
            return baked.size() - failed;
        }
    }

    public static long deferred() {
        return DEFERRED.sum();
    }

    public static long baked() {
        return BAKED.sum();
    }

    public static long bakedAfterLoading() {
        return BAKED_AFTER_LOADING.sum();
    }

    public static long failedBakes() {
        return FAILED_BAKES.sum();
    }
}
