package ferritealloy.impl;

import com.google.common.collect.MapMaker;
import ferritealloy.ducks.FreezableData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.BitStorage;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.Configuration;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.Palette;
import net.minecraft.world.level.chunk.PalettedContainer;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.VarHandle;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.LongAdder;

public final class SingleplayerChunkSharing {
    private static final VarHandle CONTAINER_DATA;
    private static final MethodHandle DATA_COPY;
    private static final MethodHandle DATA_CONFIGURATION;
    private static final MethodHandle DATA_STORAGE;
    private static final MethodHandle DATA_PALETTE;

    static {
        try {
            Class<?> dataClass = Class.forName(
                    PalettedContainer.class.getName() + "$Data", false, PalettedContainer.class.getClassLoader()
            );
            CONTAINER_DATA = MethodHandles.privateLookupIn(PalettedContainer.class, MethodHandles.lookup())
                    .findVarHandle(PalettedContainer.class, "data", dataClass);
            MethodHandles.Lookup data = MethodHandles.privateLookupIn(dataClass, MethodHandles.lookup());
            DATA_COPY = data.findVirtual(dataClass, "copy", MethodType.methodType(dataClass))
                    .asType(MethodType.methodType(Object.class, Object.class));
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

    private record Key(ResourceKey<Level> dimension, long pos) {}

    private record Offer(Object[] states, Object[] biomes) {}

    private static final ConcurrentMap<Key, Offer> OFFERS = new ConcurrentHashMap<>();
    private static final Set<Object> FROZEN_WITHOUT_MIXIN = Collections.newSetFromMap(
            new MapMaker().weakKeys().concurrencyLevel(4).makeMap()
    );

    private static final LongAdder FROZEN = new LongAdder();
    private static final LongAdder ADOPTED = new LongAdder();
    private static final LongAdder REJECTED = new LongAdder();
    private static final LongAdder MISSING = new LongAdder();
    private static final LongAdder COPIED = new LongAdder();
    private static final LongAdder UNCHANGED = new LongAdder();

    private SingleplayerChunkSharing() {}

    public static void offer(ResourceKey<Level> dimension, LevelChunk chunk) {
        LevelChunkSection[] sections = chunk.getSections();
        Object[] states = new Object[sections.length];
        Object[] biomes = new Object[sections.length];
        boolean any = false;
        for (int i = 0; i < sections.length; i++) {
            states[i] = freezeIfShareable(sections[i].getStates());
            if (sections[i].getBiomes() instanceof PalettedContainer<?> biomeContainer) {
                biomes[i] = freezeIfShareable(biomeContainer);
            }
            any |= states[i] != null || biomes[i] != null;
        }
        Key key = new Key(dimension, chunk.getPos().pack());
        if (any) {
            OFFERS.put(key, new Offer(states, biomes));
        } else {
            OFFERS.remove(key);
        }
    }

    static Object freezeIfShareable(PalettedContainer<?> container) {
        Object data = CONTAINER_DATA.getVolatile(container);
        if (!(storage(data) instanceof SimpleBitStorage)) {
            return null;
        }
        if (!isFrozen(data)) {
            freeze(data);
            FROZEN.increment();
        }
        return data;
    }

    public static void adopt(ResourceKey<Level> dimension, LevelChunk chunk) {
        Offer offer = OFFERS.remove(new Key(dimension, chunk.getPos().pack()));
        if (offer == null) {
            if (!OFFERS.isEmpty()) {
                MISSING.increment();
            }
            return;
        }
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < Math.min(sections.length, offer.states.length); i++) {
            adoptInto(sections[i].getStates(), offer.states[i]);
            if (sections[i].getBiomes() instanceof PalettedContainer<?> biomeContainer) {
                adoptInto(biomeContainer, offer.biomes[i]);
            }
        }
    }

    static void adoptInto(PalettedContainer<?> container, Object frozen) {
        if (frozen == null) {
            return;
        }
        Object own = CONTAINER_DATA.getVolatile(container);
        if (own == frozen) {
            return;
        }
        if (isFrozen(frozen) && sameContents(own, frozen) && CONTAINER_DATA.compareAndSet(container, own, frozen)) {
            ADOPTED.increment();
        } else {
            REJECTED.increment();
        }
    }

    static boolean sameContents(Object a, Object b) {
        try {
            if (!((Configuration) DATA_CONFIGURATION.invokeExact(a)).equals((Configuration) DATA_CONFIGURATION.invokeExact(b))) {
                return false;
            }
            BitStorage sa = (BitStorage) DATA_STORAGE.invokeExact(a);
            BitStorage sb = (BitStorage) DATA_STORAGE.invokeExact(b);
            if (!(sa instanceof SimpleBitStorage) || sa.getClass() != sb.getClass()
                    || sa.getBits() != sb.getBits() || sa.getSize() != sb.getSize()
                    || !Arrays.equals(sa.getRaw(), sb.getRaw())) {
                return false;
            }
            Palette<?> pa = (Palette<?>) DATA_PALETTE.invokeExact(a);
            Palette<?> pb = (Palette<?>) DATA_PALETTE.invokeExact(b);
            if (pa == pb) {
                return true;
            }
            if (pa.getClass() != pb.getClass() || pa.getSize() != pb.getSize()) {
                return false;
            }
            for (int id = 0; id < pa.getSize(); id++) {
                if (pa.valueFor(id) != pb.valueFor(id)) {
                    return false;
                }
            }
            return true;
        } catch (Throwable t) {
            throw rethrow(t);
        }
    }

    public static boolean skipUnchangedWrite(PalettedContainer<?> container, int index, Object value) {
        Object data = CONTAINER_DATA.getVolatile(container);
        if (!isFrozen(data)) {
            return false;
        }
        try {
            BitStorage storage = (BitStorage) DATA_STORAGE.invokeExact(data);
            Palette<?> palette = (Palette<?>) DATA_PALETTE.invokeExact(data);
            if (palette.valueFor(storage.get(index)) == value) {
                UNCHANGED.increment();
                return true;
            }
        } catch (Throwable t) {
            throw rethrow(t);
        }
        beforeWrite(container);
        return false;
    }

    public static void beforeWrite(PalettedContainer<?> container) {
        Object data = CONTAINER_DATA.getVolatile(container);
        if (isFrozen(data)) {
            try {
                Object copy = (Object) DATA_COPY.invokeExact(data);
                if (CONTAINER_DATA.compareAndSet(container, data, copy)) {
                    COPIED.increment();
                }
            } catch (Throwable t) {
                throw rethrow(t);
            }
        }
    }

    static boolean isFrozen(Object data) {
        if (data instanceof FreezableData freezable) {
            return freezable.ferritealloy$isFrozen();
        }
        return FROZEN_WITHOUT_MIXIN.contains(data);
    }

    private static void freeze(Object data) {
        if (data instanceof FreezableData freezable) {
            freezable.ferritealloy$freeze();
        } else {
            FROZEN_WITHOUT_MIXIN.add(data);
        }
    }

    private static BitStorage storage(Object data) {
        try {
            return (BitStorage) DATA_STORAGE.invokeExact(data);
        } catch (Throwable t) {
            throw rethrow(t);
        }
    }

    public static void clear() {
        OFFERS.clear();
    }

    public static void drop(ResourceKey<Level> dimension, int x, int z) {
        if (!OFFERS.isEmpty()) {
            OFFERS.remove(new Key(dimension, ChunkPos.pack(x, z)));
        }
    }

    public static boolean sameData(PalettedContainer<?> a, PalettedContainer<?> b) {
        return CONTAINER_DATA.getVolatile(a) == CONTAINER_DATA.getVolatile(b);
    }

    public static boolean holdsFrozenData(PalettedContainer<?> container) {
        return isFrozen(CONTAINER_DATA.getVolatile(container));
    }

    private static RuntimeException rethrow(Throwable t) {
        if (t instanceof RuntimeException r) return r;
        if (t instanceof Error e) throw e;
        return new IllegalStateException(t);
    }

    public static long frozen() {
        return FROZEN.sum();
    }

    public static long adopted() {
        return ADOPTED.sum();
    }

    public static long rejected() {
        return REJECTED.sum();
    }

    public static long missing() {
        return MISSING.sum();
    }

    public static long copiedOnWrite() {
        return COPIED.sum();
    }

    public static long unchangedWrites() {
        return UNCHANGED.sum();
    }

    public static int pendingOffers() {
        return OFFERS.size();
    }
}
