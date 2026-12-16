package ferritealloy.impl;

import it.unimi.dsi.fastutil.Hash;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectOpenCustomHashSet;
import net.minecraft.world.level.LevelHeightAccessor;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

public class SmallChunkCollectionsTest {
    private static final Hash.Strategy<Integer> STRATEGY = new Hash.Strategy<>() {
        @Override
        public int hashCode(Integer o) {
            return o == null ? 0 : o * 31;
        }

        @Override
        public boolean equals(Integer a, Integer b) {
            return Objects.equals(a, b);
        }
    };

    private static int keyLength(Object fastutilCollection) throws ReflectiveOperationException {
        Field key = fastutilCollection.getClass().getDeclaredField("key");
        key.setAccessible(true);
        return Array.getLength(key.get(fastutilCollection));
    }

    @Test
    void tablesStartAtTheSmallestSize() throws ReflectiveOperationException {
        assertEquals(33, keyLength(new ObjectOpenCustomHashSet<>(STRATEGY)));
        assertEquals(33, keyLength(new Int2ObjectOpenHashMap<>()));
        assertEquals(33, keyLength(new Object2ObjectOpenHashMap<>()));
        assertEquals(3, keyLength(SmallChunkCollections.tickSet(STRATEGY)));
        assertEquals(3, keyLength(SmallChunkCollections.sectionMap()));
        assertEquals(3, keyLength(SmallChunkCollections.blockEntityMap()));
    }

    @Test
    void tickSetBehavesLikeVanillasAndGrowsAndShrinks() throws ReflectiveOperationException {
        ObjectOpenCustomHashSet<Integer> small = SmallChunkCollections.tickSet(STRATEGY);
        Set<Integer> reference = new HashSet<>();
        Random random = new Random(36);
        for (int i = 0; i < 20_000; i++) {
            int value = random.nextInt(300);
            switch (random.nextInt(3)) {
                case 0 -> assertEquals(reference.add(value), small.add(value));
                case 1 -> assertEquals(reference.remove(value), small.remove(value));
                default -> assertEquals(reference.contains(value), small.contains(value));
            }
            assertEquals(reference.size(), small.size());
        }
        for (int i = 0; i < 300; i++) small.remove(i);
        assertTrue(small.isEmpty());
        assertTrue(keyLength(small) <= 33, "an emptied set shrinks back");
    }

    @Test
    void sectionMapBehavesLikeAMap() {
        Int2ObjectOpenHashMap<String> map = SmallChunkCollections.sectionMap();
        for (int section = -4; section < 20; section++) {
            int s = section;
            assertEquals("s" + s, map.computeIfAbsent(s, k -> "s" + k));
        }
        assertEquals(24, map.size());
        assertEquals("s3", map.remove(3));
        assertNull(map.get(3));
    }

    @Test
    void tickQueueKeepsVanillasOrder() {
        Comparator<long[]> order = Comparator.<long[]>comparingLong(t -> t[0]).thenComparingLong(t -> t[1]);
        PriorityQueue<long[]> small = SmallChunkCollections.tickQueue(order);
        PriorityQueue<long[]> vanilla = new PriorityQueue<>(order);
        Random random = new Random(36);
        long subTick = 0;
        for (int i = 0; i < 5_000; i++) {
            if (random.nextInt(3) > 0) {
                long[] tick = {random.nextInt(40), subTick++};
                small.add(tick);
                vanilla.add(tick);
            } else {
                assertSame(vanilla.poll(), small.poll());
            }
            if (i % 250 == 0) {
                assertArrayEquals(vanilla.toArray(), small.toArray(), "iteration order");
            }
        }
        while (!vanilla.isEmpty()) {
            assertSame(vanilla.poll(), small.poll());
        }
        assertTrue(small.isEmpty());
    }

    @Test
    void onlyTheGameWindowsLevelCountsAsClient() {
        assertFalse(SmallChunkCollections.isClientChunk(LevelHeightAccessor.create(-64, 384)));
        assertFalse(SmallChunkCollections.isClientChunk(null));
    }
}
