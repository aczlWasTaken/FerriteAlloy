package ferritealloy.impl;

import com.google.common.collect.MapMaker;
import ferritealloy.ducks.FreezableData;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.lighting.DataLayerStorageMap;
import net.minecraft.world.level.lighting.LayerLightEventListener;
import net.minecraft.world.level.lighting.LayerLightSectionStorage;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.lighting.LightEngine;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.LongAdder;

public final class SingleplayerLightSharing {
    private static final VarHandle ENGINE_STORAGE;
    private static final VarHandle STORAGE_VISIBLE;

    static {
        try {
            ENGINE_STORAGE = MethodHandles.privateLookupIn(LightEngine.class, MethodHandles.lookup())
                    .findVarHandle(LightEngine.class, "storage", LayerLightSectionStorage.class);
            STORAGE_VISIBLE = MethodHandles.privateLookupIn(LayerLightSectionStorage.class, MethodHandles.lookup())
                    .findVarHandle(LayerLightSectionStorage.class, "visibleSectionData", DataLayerStorageMap.class);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("FerriteAlloy: unexpected light engine layout", e);
        }
    }

    private record Key(ResourceKey<Level> dimension, long chunk) {}

    private record Offer(int minSection, DataLayer[] sky, DataLayer[] block) {}

    private static final ConcurrentMap<Key, Offer> OFFERS = new ConcurrentHashMap<>();
    private static final Set<Object> SHARED_WITHOUT_MIXIN = Collections.newSetFromMap(
            new MapMaker().weakKeys().concurrencyLevel(4).makeMap()
    );
    private static volatile boolean anyAdopted;

    private static final LongAdder OFFERED = new LongAdder();
    private static final LongAdder ADOPTED = new LongAdder();
    private static final LongAdder REJECTED = new LongAdder();
    private static final LongAdder COPIED = new LongAdder();

    private SingleplayerLightSharing() {}

    public static void offer(ResourceKey<Level> dimension, ChunkPos chunk, LevelLightEngine engine) {
        int min = engine.getMinLightSection();
        int count = engine.getLightSectionCount();
        DataLayer[] sky = published(engine.getLayerListener(LightLayer.SKY), chunk, min, count);
        DataLayer[] block = published(engine.getLayerListener(LightLayer.BLOCK), chunk, min, count);
        putOffer(dimension, chunk, min, sky, block);
    }

    static void putOffer(ResourceKey<Level> dimension, ChunkPos chunk, int minSection, DataLayer[] sky, DataLayer[] block) {
        Key key = new Key(dimension, chunk.pack());
        if (sky != null || block != null) {
            OFFERS.put(key, new Offer(minSection, sky, block));
        } else {
            OFFERS.remove(key);
        }
    }

    private static DataLayer[] published(LayerLightEventListener listener, ChunkPos chunk, int min, int count) {
        if (!(listener instanceof LightEngine<?, ?> engine)) {
            return null;
        }
        DataLayerStorageMap<?> visible = (DataLayerStorageMap<?>) STORAGE_VISIBLE.getVolatile(ENGINE_STORAGE.get(engine));
        DataLayer[] layers = null;
        for (int i = 0; i < count; i++) {
            DataLayer layer = visible.getLayer(SectionPos.asLong(chunk.x(), min + i, chunk.z()));
            if (layer != null && !layer.isDefinitelyHomogenous()) {
                if (layers == null) {
                    layers = new DataLayer[count];
                }
                markShared(layer);
                layers[i] = layer;
                OFFERED.increment();
            }
        }
        return layers;
    }

    public static DataLayer adopt(ResourceKey<Level> dimension, LightLayer type, SectionPos pos, DataLayer received) {
        if (received == null || received.isDefinitelyHomogenous() || OFFERS.isEmpty()) {
            return received;
        }
        Offer offer = OFFERS.get(new Key(dimension, ChunkPos.pack(pos.x(), pos.z())));
        if (offer == null) {
            return received;
        }
        DataLayer[] layers = type == LightLayer.SKY ? offer.sky : offer.block;
        int index = pos.y() - offer.minSection;
        if (layers == null || index < 0 || index >= layers.length || layers[index] == null) {
            return received;
        }
        DataLayer shared = layers[index];
        if (isShared(shared) && !shared.isDefinitelyHomogenous() && Arrays.equals(received.getData(), shared.getData())) {
            anyAdopted = true;
            ADOPTED.increment();
            return shared;
        }
        REJECTED.increment();
        return received;
    }

    public static void finishChunk(ResourceKey<Level> dimension, int chunkX, int chunkZ) {
        if (!OFFERS.isEmpty()) {
            OFFERS.remove(new Key(dimension, ChunkPos.pack(chunkX, chunkZ)));
        }
    }

    public static void dropDimension(ResourceKey<Level> dimension) {
        OFFERS.keySet().removeIf(key -> key.dimension().equals(dimension));
    }

    public static void beforeWrite(DataLayerStorageMap<?> updating, LongSet changedSections, long section) {
        if (!anyAdopted) {
            return;
        }
        DataLayer layer = updating.getLayer(section);
        if (layer != null && isShared(layer) && changedSections.contains(section)) {
            updating.copyDataLayer(section);
            COPIED.increment();
        }
    }

    static boolean isShared(DataLayer layer) {
        if (layer instanceof FreezableData freezable) {
            return freezable.ferritealloy$isFrozen();
        }
        return SHARED_WITHOUT_MIXIN.contains(layer);
    }

    static void markShared(DataLayer layer) {
        if (layer instanceof FreezableData freezable) {
            freezable.ferritealloy$freeze();
        } else {
            SHARED_WITHOUT_MIXIN.add(layer);
        }
    }

    public static void clear() {
        OFFERS.clear();
    }

    public static long offered() {
        return OFFERED.sum();
    }

    public static long adopted() {
        return ADOPTED.sum();
    }

    public static long rejected() {
        return REJECTED.sum();
    }

    public static long copiedOnWrite() {
        return COPIED.sum();
    }

    public static int pendingOffers() {
        return OFFERS.size();
    }
}
