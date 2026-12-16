package ferritealloy.impl;

import com.google.common.collect.MapMaker;
import net.minecraft.util.BitStorage;
import net.minecraft.util.ZeroBitStorage;
import net.minecraft.world.level.chunk.Configuration;
import net.minecraft.world.level.chunk.Palette;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.SingleValuePalette;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.VarHandle;
import java.util.List;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.LongAdder;

public final class SingleValueContainers {
    private static final VarHandle CONTAINER_DATA;
    private static final VarHandle PALETTE_VALUE;
    private static final MethodHandle DATA_NEW;
    private static final MethodHandle DATA_CONFIGURATION;
    private static final MethodHandle DATA_STORAGE;
    private static final MethodHandle DATA_PALETTE;

    static {
        try {
            Class<?> dataClass = Class.forName(
                    PalettedContainer.class.getName() + "$Data", false, PalettedContainer.class.getClassLoader()
            );
            MethodHandles.Lookup container = MethodHandles.privateLookupIn(PalettedContainer.class, MethodHandles.lookup());
            CONTAINER_DATA = container.findVarHandle(PalettedContainer.class, "data", dataClass);
            PALETTE_VALUE = MethodHandles.privateLookupIn(SingleValuePalette.class, MethodHandles.lookup())
                    .findVarHandle(SingleValuePalette.class, "value", Object.class);
            MethodHandles.Lookup data = MethodHandles.privateLookupIn(dataClass, MethodHandles.lookup());
            DATA_NEW = data.findConstructor(
                    dataClass, MethodType.methodType(void.class, Configuration.class, BitStorage.class, Palette.class)
            ).asType(MethodType.methodType(Object.class, Configuration.class, BitStorage.class, Palette.class));
            DATA_CONFIGURATION = data.findVirtual(dataClass, "configuration", MethodType.methodType(Configuration.class))
                    .asType(MethodType.methodType(Configuration.class, Object.class));
            DATA_STORAGE = data.findVirtual(dataClass, "storage", MethodType.methodType(BitStorage.class))
                    .asType(MethodType.methodType(BitStorage.class, Object.class));
            DATA_PALETTE = data.findVirtual(dataClass, "palette", MethodType.methodType(Palette.class))
                    .asType(MethodType.methodType(Palette.class, Object.class));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("FerriteAlloy: unexpected PalettedContainer layout", e);
        }
    }

    private static final ConcurrentMap<Key, Object> CACHE = new MapMaker()
            .weakValues()
            .concurrencyLevel(4)
            .makeMap();
    private static final LongAdder SHARED = new LongAdder();
    private static final LongAdder NEW = new LongAdder();
    private static final LongAdder UNSHARED = new LongAdder();

    private SingleValueContainers() {}

    private record Key(Configuration configuration, int size, Object value) {
        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && k.value == value && k.size == size && k.configuration.equals(configuration);
        }

        @Override
        public int hashCode() {
            return 31 * (31 * configuration.hashCode() + size) + System.identityHashCode(value);
        }
    }

    private static Object singleValue(Object data) throws Throwable {
        if (!((BitStorage) DATA_STORAGE.invokeExact(data) instanceof ZeroBitStorage)) return null;
        if (!((Palette<?>) DATA_PALETTE.invokeExact(data) instanceof SingleValuePalette<?> palette)) return null;
        return PALETTE_VALUE.get(palette);
    }

    public static void share(PalettedContainer<?> container) {
        try {
            Object data = CONTAINER_DATA.getVolatile(container);
            Object value = singleValue(data);
            if (value == null) return;
            BitStorage storage = (BitStorage) DATA_STORAGE.invokeExact(data);
            Key key = new Key((Configuration) DATA_CONFIGURATION.invokeExact(data), storage.getSize(), value);
            Object shared = CACHE.putIfAbsent(key, data);
            if (shared == null || shared == data) {
                NEW.increment();
            } else if (CONTAINER_DATA.compareAndSet(container, data, shared)) {
                SHARED.increment();
            }
        } catch (Throwable t) {
            throw rethrow(t);
        }
    }

    public static void unshare(PalettedContainer<?> container) {
        try {
            Object data = CONTAINER_DATA.getVolatile(container);
            Object value = singleValue(data);
            if (value == null) return;
            Configuration configuration = (Configuration) DATA_CONFIGURATION.invokeExact(data);
            BitStorage storage = (BitStorage) DATA_STORAGE.invokeExact(data);
            if (CACHE.get(new Key(configuration, storage.getSize(), value)) != data) return;
            Object own = (Object) DATA_NEW.invokeExact(configuration, storage, (Palette<?>) new SingleValuePalette<>(List.of(value)));
            if (CONTAINER_DATA.compareAndSet(container, data, own)) {
                UNSHARED.increment();
            }
        } catch (Throwable t) {
            throw rethrow(t);
        }
    }

    public static boolean sameData(PalettedContainer<?> a, PalettedContainer<?> b) {
        return CONTAINER_DATA.getVolatile(a) == CONTAINER_DATA.getVolatile(b);
    }

    private static RuntimeException rethrow(Throwable t) {
        if (t instanceof RuntimeException r) return r;
        if (t instanceof Error e) throw e;
        return new IllegalStateException(t);
    }

    public static long shared() {
        return SHARED.sum();
    }

    public static long created() {
        return NEW.sum();
    }

    public static long unshared() {
        return UNSHARED.sum();
    }
}
