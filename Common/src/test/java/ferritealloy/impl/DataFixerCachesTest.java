package ferritealloy.impl;

import com.mojang.datafixers.DataFixer;
import com.mojang.serialization.Dynamic;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

public class DataFixerCachesTest {
    private static final int[] OLD_VERSIONS = {2576, 2730, 2975, 3218, 3465, 3700, 3955};

    private static DataFixer fixer;
    private static int current;

    @BeforeAll
    public static void bootstrap() {
        System.setProperty(DataFixerCaches.IDLE_SECONDS_PROPERTY, Long.toString(TimeUnit.DAYS.toSeconds(1)));
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        fixer = DataFixers.getDataFixer();
        current = SharedConstants.getCurrentVersion().dataVersion().version();
    }

    private static ListTag ints(int... values) {
        ListTag list = new ListTag();
        for (int value : values) {
            list.add(IntTag.valueOf(value));
        }
        return list;
    }

    private static CompoundTag oldStructure() {
        CompoundTag tag = new CompoundTag();
        tag.put("size", ints(2, 1, 1));
        ListTag palette = new ListTag();
        CompoundTag chest = new CompoundTag();
        chest.putString("Name", "minecraft:chest");
        CompoundTag props = new CompoundTag();
        props.putString("facing", "north");
        props.putString("type", "single");
        props.putString("waterlogged", "false");
        chest.put("Properties", props);
        palette.add(chest);
        CompoundTag stone = new CompoundTag();
        stone.putString("Name", "minecraft:stone");
        palette.add(stone);
        tag.put("palette", palette);

        ListTag blocks = new ListTag();
        CompoundTag chestBlock = new CompoundTag();
        chestBlock.put("pos", ints(0, 0, 0));
        chestBlock.putInt("state", 0);
        CompoundTag chestNbt = new CompoundTag();
        chestNbt.putString("id", "minecraft:chest");
        chestNbt.putString("LootTable", "minecraft:chests/simple_dungeon");
        ListTag items = new ListTag();
        CompoundTag item = new CompoundTag();
        item.putByte("Slot", (byte) 0);
        item.putString("id", "minecraft:diamond_sword");
        item.putByte("Count", (byte) 1);
        CompoundTag itemTag = new CompoundTag();
        itemTag.putInt("Damage", 3);
        item.put("tag", itemTag);
        items.add(item);
        chestNbt.put("Items", items);
        chestBlock.put("nbt", chestNbt);
        blocks.add(chestBlock);
        CompoundTag stoneBlock = new CompoundTag();
        stoneBlock.put("pos", ints(1, 0, 0));
        stoneBlock.putInt("state", 1);
        blocks.add(stoneBlock);
        tag.put("blocks", blocks);

        ListTag entities = new ListTag();
        CompoundTag entity = new CompoundTag();
        ListTag pos = new ListTag();
        pos.add(DoubleTag.valueOf(1.5));
        pos.add(DoubleTag.valueOf(1.0));
        pos.add(DoubleTag.valueOf(0.5));
        entity.put("pos", pos);
        entity.put("blockPos", ints(1, 1, 0));
        CompoundTag zombie = new CompoundTag();
        zombie.putString("id", "minecraft:zombie");
        zombie.putString("CustomName", "{\"text\":\"Bob\"}");
        zombie.putBoolean("PersistenceRequired", true);
        entity.put("nbt", zombie);
        entities.add(entity);
        tag.put("entities", entities);
        return tag;
    }

    private static Tag upgrade(int version) {
        DataFixerCaches.upgradeStarted();
        try {
            return fixer.update(References.STRUCTURE, new Dynamic<>(NbtOps.INSTANCE, oldStructure()), version, current)
                    .getValue();
        } finally {
            DataFixerCaches.upgradeFinished();
        }
    }

    @Test
    public void findsAllFourConcurrentCaches() {
        List<DataFixerCaches.NamedCache> caches = DataFixerCaches.findCaches(DataFixer.class.getClassLoader());
        assertNotNull(caches, "DFU's cache fields changed");
        assertEquals(
                List.of("Type.REWRITE_CACHE", "Fold.HMAP_CACHE", "Fold.HMAP_APPLY_CACHE",
                        "Instances.TAGGED_CHOICE_TYPE_CACHE"),
                caches.stream().map(DataFixerCaches.NamedCache::name).toList()
        );
        for (DataFixerCaches.NamedCache cache : caches) {
            assertInstanceOf(ConcurrentMap.class, cache.map(), cache.name());
        }
    }

    @Test
    public void idleOnlyWithoutUpgradesForTheWholeIdleTime() {
        long idle = TimeUnit.SECONDS.toNanos(30);
        long last = 1_000_000_000L;
        assertFalse(DataFixerCaches.isIdle(1, last, last + 10 * idle, idle), "an upgrade is running");
        assertFalse(DataFixerCaches.isIdle(0, last, last + idle - 1, idle), "too recent");
        assertTrue(DataFixerCaches.isIdle(0, last, last + idle, idle));
        assertTrue(DataFixerCaches.isIdle(0, Long.MAX_VALUE - 5, Long.MAX_VALUE - 5 + idle, idle));
        assertTrue(DataFixerCaches.isIdle(0, -idle - 3, -3, idle));
    }

    @Test
    public void upgradesStillGiveTheSameResultAfterClearing() {
        List<Tag> first = new ArrayList<>();
        for (int version : OLD_VERSIONS) {
            first.add(upgrade(version));
        }
        assertNotEquals(oldStructure(), first.get(0));
        long entries = DataFixerCaches.cachedEntries();
        assertTrue(entries > 0, "upgrades should fill DFU's caches");

        long cleared = DataFixerCaches.clearAll();
        assertTrue(cleared >= entries, cleared + " < " + entries);
        assertEquals(0, DataFixerCaches.cachedEntries());

        for (int i = 0; i < OLD_VERSIONS.length; i++) {
            assertEquals(first.get(i), upgrade(OLD_VERSIONS[i]), "after clearing, version " + OLD_VERSIONS[i]);
        }
        assertTrue(DataFixerCaches.cachedEntries() > 0, "the caches fill again on demand");
        for (int i = 0; i < OLD_VERSIONS.length; i++) {
            assertEquals(first.get(i), upgrade(OLD_VERSIONS[i]), "warm again, version " + OLD_VERSIONS[i]);
        }
    }

    @Test
    public void clearingWhileOtherThreadsUpgradeGivesTheSameResults() throws Exception {
        List<Tag> expected = new ArrayList<>();
        for (int version : OLD_VERSIONS) {
            expected.add(upgrade(version));
        }
        AtomicBoolean done = new AtomicBoolean();
        Thread clearer = new Thread(() -> {
            while (!done.get()) {
                DataFixerCaches.clearAll();
                Thread.onSpinWait();
            }
        });
        clearer.start();
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            List<Future<?>> futures = new ArrayList<>();
            for (int t = 0; t < 4; t++) {
                int offset = t;
                futures.add(pool.submit(() -> {
                    for (int round = 0; round < 3; round++) {
                        for (int i = 0; i < OLD_VERSIONS.length; i++) {
                            int index = (i + offset) % OLD_VERSIONS.length;
                            assertEquals(expected.get(index), upgrade(OLD_VERSIONS[index]),
                                    "version " + OLD_VERSIONS[index] + " while clearing");
                        }
                    }
                    return null;
                }));
            }
            for (Future<?> future : futures) {
                future.get(5, TimeUnit.MINUTES);
            }
        } finally {
            done.set(true);
            clearer.join();
            pool.shutdownNow();
        }
    }

    @Test
    public void clearIfIdleWaitsForRunningUpgrades() {
        upgrade(OLD_VERSIONS[0]);
        assertTrue(DataFixerCaches.cachedEntries() > 0);
        long idle = TimeUnit.SECONDS.toNanos(30);
        long farFuture = System.nanoTime() + TimeUnit.DAYS.toNanos(1);

        DataFixerCaches.upgradeStarted();
        try {
            assertEquals(0, DataFixerCaches.clearIfIdle(farFuture, idle), "must not clear during an upgrade");
        } finally {
            DataFixerCaches.upgradeFinished();
        }
        assertEquals(0, DataFixerCaches.clearIfIdle(System.nanoTime(), idle), "an upgrade just finished");
        long clears = DataFixerCaches.clears();
        assertTrue(DataFixerCaches.clearIfIdle(farFuture, idle) > 0);
        assertEquals(clears + 1, DataFixerCaches.clears());
        assertEquals(0, DataFixerCaches.cachedEntries());
        assertEquals(0, DataFixerCaches.clearIfIdle(farFuture, idle), "nothing left to clear");
    }

    @Test
    public void reportRecomputeCost() throws InterruptedException {
        for (int round = 1; round <= 3; round++) {
            DataFixerCaches.clearAll();
            long heapEmpty = usedHeapAfterGc();
            StringBuilder report = new StringBuilder("DFU recompute cost round " + round + " (STRUCTURE, ms): ");
            long totalCold = 0;
            for (int version : OLD_VERSIONS) {
                long start = System.nanoTime();
                upgrade(version);
                long cold = System.nanoTime() - start;
                start = System.nanoTime();
                upgrade(version);
                long warm = System.nanoTime() - start;
                totalCold += cold;
                report.append(String.format("%d: %.1f cold / %.2f warm; ", version, cold / 1e6, warm / 1e6));
            }
            long heapFull = usedHeapAfterGc();
            report.append(String.format("total cold %.1f ms; %d entries, about %.1f MB", totalCold / 1e6,
                    DataFixerCaches.cachedEntries(), (heapFull - heapEmpty) / 1048576.0));
            System.out.println(report);
        }
        StringBuilder perCache = new StringBuilder("DFU caches cleared one by one: ");
        long before = usedHeapAfterGc();
        for (DataFixerCaches.NamedCache cache : DataFixerCaches.findCaches(DataFixer.class.getClassLoader())) {
            int size = cache.map().size();
            cache.map().clear();
            long after = usedHeapAfterGc();
            perCache.append(String.format("%s %d entries, %.1f MB; ", cache.name(), size, (before - after) / 1048576.0));
            before = after;
        }
        System.out.println(perCache);
    }

    @Test
    public void reportKeepingTaggedChoiceTypes() throws InterruptedException {
        org.junit.jupiter.api.Assumptions.assumeTrue("1".equals(System.getenv("FERRITEALLOY_TIMING_TESTS")));
        List<DataFixerCaches.NamedCache> caches = DataFixerCaches.findCaches(DataFixer.class.getClassLoader());
        for (int round = 1; round <= 4; round++) {
            for (boolean keepTagged : new boolean[]{false, true}) {
                clearCaches(caches, false);
                usedHeapAfterGc();
                for (int version : OLD_VERSIONS) {
                    upgrade(version);
                }
                long heapFilled = usedHeapAfterGc();
                long entriesFilled = DataFixerCaches.cachedEntries();
                clearCaches(caches, keepTagged);
                long heapAfterClear = usedHeapAfterGc();
                long entriesKept = DataFixerCaches.cachedEntries();
                long start = System.nanoTime();
                upgrade(OLD_VERSIONS[0]);
                long first = System.nanoTime() - start;
                long all = first;
                for (int i = 1; i < OLD_VERSIONS.length; i++) {
                    start = System.nanoTime();
                    upgrade(OLD_VERSIONS[i]);
                    all += System.nanoTime() - start;
                }
                System.out.println(String.format("DFU partial clear round %d keepTagged=%b: filled %d entries %.1f MB;"
                                + " after clear %d entries, %.1f MB freed; first upgrade after %.1f ms, all seven %.1f ms",
                        round, keepTagged, entriesFilled, heapFilled / 1048576.0, entriesKept,
                        (heapFilled - heapAfterClear) / 1048576.0, first / 1e6, all / 1e6));
            }
        }
    }

    private static void clearCaches(List<DataFixerCaches.NamedCache> caches, boolean keepTagged) {
        for (DataFixerCaches.NamedCache cache : caches) {
            if (!(keepTagged && cache.name().contains("TAGGED_CHOICE"))) {
                cache.map().clear();
            }
        }
    }

    private static long usedHeapAfterGc() throws InterruptedException {
        for (int i = 0; i < 3; i++) {
            System.gc();
            Thread.sleep(50);
        }
        Runtime runtime = Runtime.getRuntime();
        return runtime.totalMemory() - runtime.freeMemory();
    }
}
