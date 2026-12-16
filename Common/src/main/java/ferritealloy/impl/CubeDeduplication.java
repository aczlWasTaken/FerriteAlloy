package ferritealloy.impl;

import com.google.common.collect.MapMaker;
import com.google.common.collect.Sets;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.Direction;

import java.util.Set;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.LongAdder;

public final class CubeDeduplication {
    private static final ConcurrentMap<Key, ModelPart.Polygon[]> CACHE = new MapMaker()
            .weakValues()
            .concurrencyLevel(4)
            .makeMap();
    private static final LongAdder HITS = new LongAdder();
    private static final LongAdder MISSES = new LongAdder();

    private CubeDeduplication() {}

    public record Key(
            int texU, int texV,
            float originX, float originY, float originZ,
            float dimX, float dimY, float dimZ,
            float growX, float growY, float growZ,
            boolean mirror,
            float texWidth, float texHeight,
            Set<Direction> visibleFaces
    ) {}

    public static Key key(
            int texU, int texV,
            float originX, float originY, float originZ,
            float dimX, float dimY, float dimZ,
            float growX, float growY, float growZ,
            boolean mirror,
            float texWidth, float texHeight,
            Set<Direction> visibleFaces
    ) {
        return new Key(
                texU, texV, originX, originY, originZ, dimX, dimY, dimZ, growX, growY, growZ, mirror,
                texWidth, texHeight, Sets.immutableEnumSet(visibleFaces)
        );
    }

    public static ModelPart.Polygon[] deduplicate(Key key, ModelPart.Polygon[] fresh) {
        ModelPart.Polygon[] existing = CACHE.putIfAbsent(key, fresh);
        if (existing != null) {
            HITS.increment();
            return existing;
        }
        MISSES.increment();
        return fresh;
    }

    public static long hits() {
        return HITS.sum();
    }

    public static long misses() {
        return MISSES.sum();
    }

    public static int cachedEntries() {
        return CACHE.size();
    }
}
