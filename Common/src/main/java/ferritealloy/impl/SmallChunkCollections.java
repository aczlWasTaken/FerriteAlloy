package ferritealloy.impl;

import it.unimi.dsi.fastutil.Hash;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectOpenCustomHashSet;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;

import java.util.Comparator;
import java.util.PriorityQueue;

public final class SmallChunkCollections {
    private SmallChunkCollections() {}

    public static <K> ObjectOpenCustomHashSet<K> tickSet(Hash.Strategy<? super K> strategy) {
        return new ObjectOpenCustomHashSet<>(0, strategy);
    }

    public static <E> PriorityQueue<E> tickQueue(Comparator<? super E> order) {
        return new PriorityQueue<>(1, order);
    }

    public static <V> Int2ObjectOpenHashMap<V> sectionMap() {
        return new Int2ObjectOpenHashMap<>(0);
    }

    public static <K, V> Object2ObjectOpenHashMap<K, V> blockEntityMap() {
        return new Object2ObjectOpenHashMap<>(0);
    }

    public static boolean isClientChunk(LevelHeightAccessor heightAccessor) {
        return heightAccessor instanceof Level level && level.isClientSide();
    }
}
