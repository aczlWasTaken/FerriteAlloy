package ferritealloy.impl;

import net.minecraft.core.BlockPos;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.SavedTick;
import net.minecraft.world.ticks.ScheduledTick;
import net.minecraft.world.ticks.TickPriority;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

public class PendingTicksTest {
    private static final List<String> TYPES = List.of("water", "lava", "flowing_water", "redstone_wire", "observer");
    private static final TickPriority[] PRIORITIES = TickPriority.values();

    private static List<SavedTick<String>> randomTicks(Random random, int count, int spread) {
        List<SavedTick<String>> ticks = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            ticks.add(new SavedTick<>(
                    TYPES.get(random.nextInt(TYPES.size())),
                    new BlockPos(random.nextInt(spread), random.nextInt(spread) - 64, random.nextInt(spread)),
                    random.nextInt(40) - 5,
                    PRIORITIES[random.nextInt(PRIORITIES.length)]
            ));
        }
        return ticks;
    }

    @Test
    void packedListHoldsTheSameTicksInOrder() {
        List<SavedTick<String>> ticks = new ArrayList<>(randomTicks(new Random(1), 500, 16));
        ticks.add(new SavedTick<>("water", new BlockPos(-33_554_432, -2048, 33_554_431), Integer.MIN_VALUE,
                TickPriority.EXTREMELY_HIGH));
        ticks.add(new SavedTick<>("lava", new BlockPos(33_554_431, 2047, -33_554_432), Integer.MAX_VALUE,
                TickPriority.EXTREMELY_LOW));
        List<SavedTick<String>> packed = PendingTicks.pack(ticks);
        assertInstanceOf(PendingTicks.Packed.class, packed);
        assertEquals(ticks, packed);
        assertEquals(ticks.size(), packed.size());
        assertEquals(TYPES.size(), ((PendingTicks.Packed<?>) packed).typeCount());
        for (int i = 0; i < ticks.size(); i++) {
            assertSame(ticks.get(i).type(), packed.get(i).type(), "types are kept by identity");
        }
        assertThrows(IndexOutOfBoundsException.class, () -> packed.get(ticks.size()));
        assertThrows(UnsupportedOperationException.class, () -> packed.add(ticks.getFirst()));
        assertSame(packed, PendingTicks.pack(packed));
    }

    @Test
    void listsItCantHoldExactlyStayAsTheyWere() {
        List<SavedTick<String>> one = randomTicks(new Random(2), 1, 16);
        assertSame(one, PendingTicks.pack(one));
        List<SavedTick<String>> empty = List.of();
        assertSame(empty, PendingTicks.pack(empty));
        assertNull(PendingTicks.pack(null));

        List<SavedTick<String>> outOfRange = new ArrayList<>(randomTicks(new Random(3), 10, 16));
        outOfRange.add(new SavedTick<>("water", new BlockPos(40_000_000, 0, 0), 1, TickPriority.NORMAL));
        assertSame(outOfRange, PendingTicks.pack(outOfRange));

        List<SavedTick<String>> manyTypes = new ArrayList<>();
        for (int i = 0; i <= PendingTicks.MAX_TYPES; i++) {
            manyTypes.add(new SavedTick<>("type" + i, new BlockPos(i, 0, 0), 1, TickPriority.NORMAL));
        }
        assertSame(manyTypes, PendingTicks.pack(manyTypes));
        assertInstanceOf(PendingTicks.Packed.class, PendingTicks.pack(manyTypes.subList(0, PendingTicks.MAX_TYPES)));

        List<SavedTick<String>> withNull = new ArrayList<>(randomTicks(new Random(4), 10, 16));
        withNull.add(null);
        assertSame(withNull, PendingTicks.pack(withNull));
    }

    @Test
    void vanillaContainerBehavesTheSameWithThePackedList() {
        Random random = new Random(5);
        for (int round = 0; round < 20; round++) {
            List<SavedTick<String>> ticks = randomTicks(random, 1 + random.nextInt(400), 1 + random.nextInt(16));
            LevelChunkTicks<String> vanilla = new LevelChunkTicks<>(ticks);
            LevelChunkTicks<String> packed = new LevelChunkTicks<>(PendingTicks.pack(ticks));
            long gameTime = 1_000 + random.nextInt(1_000);

            assertEquals(vanilla.count(), packed.count());
            assertEquals(vanilla.pack(gameTime), packed.pack(gameTime));
            vanilla.unpack(gameTime);
            packed.unpack(gameTime);
            assertEquals(vanilla.count(), packed.count());
            assertEquals(vanilla.pack(gameTime), packed.pack(gameTime));
            ScheduledTick<String> a;
            while ((a = vanilla.poll()) != null) {
                assertEquals(a, packed.poll());
            }
            assertNull(packed.poll());
        }
    }

    private static Set<ScheduledTick<?>> probeSet(LevelChunkTicks<?> ticks) throws ReflectiveOperationException {
        Field field = LevelChunkTicks.class.getDeclaredField("ticksPerPosition");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        Set<ScheduledTick<?>> set = (Set<ScheduledTick<?>>) field.get(ticks);
        return set;
    }

    @Test
    void lateProbesGiveVanillasAnswers() throws ReflectiveOperationException {
        Random random = new Random(6);
        for (int round = 0; round < 200; round++) {
            int spread = 1 + random.nextInt(6);
            List<SavedTick<String>> ticks = randomTicks(random, random.nextInt(60), spread);
            LevelChunkTicks<String> vanilla = new LevelChunkTicks<>(ticks);
            LevelChunkTicks<String> lazy = new LevelChunkTicks<>(PendingTicks.pack(ticks));
            Set<ScheduledTick<?>> lazySet = probeSet(lazy);
            lazySet.clear();
            boolean[] missing = {!ticks.isEmpty()};
            List<SavedTick<String>> pending = PendingTicks.pack(ticks);
            Runnable addProbes = () -> {
                if (missing[0]) {
                    missing[0] = false;
                    PendingTicks.addProbes(lazySet, pending);
                }
            };

            long gameTime = 100;
            long subTick = 0;
            boolean unpacked = false;
            for (int step = 0; step < 300; step++) {
                String type = TYPES.get(random.nextInt(TYPES.size()));
                BlockPos pos = new BlockPos(random.nextInt(spread), random.nextInt(spread) - 64, random.nextInt(spread));
                switch (random.nextInt(unpacked ? 5 : 6)) {
                    case 0 -> {
                        ScheduledTick<String> tick = new ScheduledTick<>(type, pos, gameTime + random.nextInt(10),
                                PRIORITIES[random.nextInt(PRIORITIES.length)], subTick++);
                        vanilla.schedule(tick);
                        addProbes.run();
                        lazy.schedule(tick);
                    }
                    case 1 -> {
                        boolean expected = vanilla.hasScheduledTick(pos, type);
                        addProbes.run();
                        assertEquals(expected, lazy.hasScheduledTick(pos, type));
                    }
                    case 2 -> assertEquals(vanilla.poll(), lazy.poll());
                    case 3 -> {
                        int x = random.nextInt(spread);
                        vanilla.removeIf(t -> t.pos().getX() == x);
                        lazy.removeIf(t -> t.pos().getX() == x);
                    }
                    case 4 -> {
                        gameTime++;
                        assertEquals(vanilla.count(), lazy.count());
                        assertEquals(vanilla.pack(gameTime), lazy.pack(gameTime));
                    }
                    default -> {
                        vanilla.unpack(gameTime);
                        addProbes.run();
                        lazy.unpack(gameTime);
                        unpacked = true;
                    }
                }
                assertEquals(vanilla.getAll().toList(), lazy.getAll().toList());
            }
            addProbes.run();
            Set<ScheduledTick<?>> vanillaSet = probeSet(vanilla);
            assertEquals(vanillaSet.size(), lazySet.size());
            assertTrue(vanillaSet.containsAll(lazySet) && lazySet.containsAll(vanillaSet));
        }
    }
}
