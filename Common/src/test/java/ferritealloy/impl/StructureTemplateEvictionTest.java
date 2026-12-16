package ferritealloy.impl;

import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.junit.jupiter.api.Test;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

public class StructureTemplateEvictionTest {
    private static final int IDLE = 300;

    static final class Fake implements StructureTemplateEviction.Tracked {
        final String id;
        int lastUse;
        volatile boolean pinned;

        Fake(String id) {
            this.id = id;
        }

        @Override
        public int ferritealloy$lastUse() {
            return lastUse;
        }

        @Override
        public void ferritealloy$setLastUse(int now) {
            lastUse = now;
        }

        @Override
        public boolean ferritealloy$isPinned() {
            return pinned;
        }

        @Override
        public void ferritealloy$pin() {
            pinned = true;
        }
    }

    private final Map<String, Optional<Fake>> cache = new ConcurrentHashMap<>();
    private final StructureTemplateEviction<String, Fake> eviction = new StructureTemplateEviction<>();
    private final AtomicInteger fileLoads = new AtomicInteger();

    private Fake get(String id, int now) {
        Optional<Fake> result = cache.computeIfAbsent(id, key -> {
            Fake back = eviction.resurrect(key);
            if (back != null) {
                return Optional.of(back);
            }
            if (key.startsWith("missing")) {
                return Optional.empty();
            }
            fileLoads.incrementAndGet();
            return Optional.of(new Fake(key));
        });
        result.ifPresent(t -> t.ferritealloy$setLastUse(now));
        return result.orElse(null);
    }

    @Test
    void evictsOnlyTemplatesIdleForTheTimeout() {
        Fake old = get("old", 100);
        Fake recent = get("recent", 350);
        assertEquals(1, eviction.sweep(cache, 100 + IDLE, IDLE));
        assertFalse(cache.containsKey("old"));
        assertSame(recent, cache.get("recent").orElseThrow());
        assertEquals(0, eviction.sweep(cache, 350 + IDLE - 1, IDLE));
        assertTrue(cache.containsKey("recent"));
        assertNotNull(old);
    }

    @Test
    void pinnedTemplatesAndMissingIdsStay() {
        Fake edited = get("edited", 1);
        StructureTemplateEviction.pin(edited);
        assertNull(get("missing/thing", 1));
        assertEquals(0, eviction.sweep(cache, 10_000, IDLE));
        assertSame(edited, cache.get("edited").orElseThrow());
        assertTrue(cache.get("missing/thing").isEmpty());
    }

    @Test
    void createdByGetOrCreateIsPinned() {
        Optional<Fake> created = Optional.of(new Fake("new"));
        StructureTemplateEviction.pinCreated(created);
        cache.put("new", created);
        assertEquals(0, eviction.sweep(cache, 10_000, IDLE));
        assertTrue(created.get().pinned);
        StructureTemplateEviction.pinCreated(Optional.empty());
        StructureTemplateEviction.pinCreated("not an optional");
    }

    @Test
    void loadPinsOnlyTemplatesAlreadyHandedOut() {
        Fake loading = new Fake("loading");
        StructureTemplateEviction.onLoad(loading);
        assertFalse(loading.pinned, "a template source loading a fresh template must not pin it");
        Fake handedOut = get("handed", 5);
        StructureTemplateEviction.onLoad(handedOut);
        assertTrue(handedOut.pinned, "load() on a template the cache handed out changes it in memory");
    }

    @Test
    void heldTemplateComesBackAsTheSameInstanceWithoutAFileRead() {
        Fake held = get("piece", 1);
        assertEquals(1, eviction.sweep(cache, 1 + IDLE, IDLE));
        assertEquals(1, fileLoads.get());
        long resurrections = StructureTemplateEviction.resurrections();
        assertSame(held, get("piece", 2 + IDLE));
        assertEquals(1, fileLoads.get(), "no second file read while something holds the template");
        assertEquals(resurrections + 1, StructureTemplateEviction.resurrections());
        assertSame(held, cache.get("piece").orElseThrow());
    }

    @Test
    void freedTemplateIsLoadedAgain() {
        WeakReference<Fake> probe = loadAndEvict("freed");
        assumeTrue(collect(probe), "the garbage collector didn't free the template");
        long reloads = StructureTemplateEviction.reloads();
        Fake again = get("freed", 1_000);
        assertNotNull(again);
        assertEquals("freed", again.id);
        assertEquals(2, fileLoads.get());
        assertEquals(reloads + 1, StructureTemplateEviction.reloads());
        assertEquals(new StructureTemplateEviction.Snapshot(1, 0, 0, 0), eviction.snapshot(cache));
    }

    private WeakReference<Fake> loadAndEvict(String id) {
        Fake template = get(id, 1);
        assertEquals(1, eviction.sweep(cache, 1 + IDLE, IDLE));
        return new WeakReference<>(template);
    }

    private static boolean collect(WeakReference<?> probe) {
        for (int i = 0; i < 50 && probe.get() != null; i++) {
            System.gc();
            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return probe.get() == null;
    }

    @Test
    void entryReplacedDuringTheSweepIsLeftAlone() {
        Fake replacement = new Fake("x");
        Map<String, Optional<Fake>> racing = new ConcurrentHashMap<>() {
            @Override
            public boolean remove(Object key, Object value) {
                put((String) key, Optional.of(replacement));
                return super.remove(key, value);
            }
        };
        racing.put("x", Optional.of(new Fake("x")));
        assertEquals(0, eviction.sweep(racing, 10_000, IDLE));
        assertSame(replacement, racing.get("x").orElseThrow());
        assertNull(eviction.resurrect("x"), "the weak reference must be dropped when the entry wasn't evicted");
    }

    @Test
    void templatePinnedWhileBeingEvictedIsPutBack() {
        Fake template = new Fake("x");
        Map<String, Optional<Fake>> racing = new ConcurrentHashMap<>() {
            @Override
            public boolean remove(Object key, Object value) {
                boolean removed = super.remove(key, value);
                template.ferritealloy$pin();
                return removed;
            }
        };
        racing.put("x", Optional.of(template));
        assertEquals(0, eviction.sweep(racing, 10_000, IDLE));
        assertSame(template, racing.get("x").orElseThrow());
        assertNull(eviction.resurrect("x"));
    }

    @Test
    void removeAndResourceReloadForgetEvictedTemplates() {
        Fake a = get("a", 1);
        Fake b = get("b", 1);
        assertEquals(2, eviction.sweep(cache, 1 + IDLE, IDLE));
        assertEquals(new StructureTemplateEviction.Snapshot(0, 0, 2, 0), eviction.snapshot(cache));
        eviction.forget("a");
        assertNotSame(a, get("a", 400));
        cache.clear();
        eviction.clear();
        assertNotSame(b, get("b", 400));
        assertEquals(4, fileLoads.get());
    }

    @Test
    void tickSweepsOnlyEveryInterval() {
        int interval = StructureTemplateEviction.SWEEP_INTERVAL_SECONDS;
        get("t", 1);
        long sweeps = StructureTemplateEviction.sweeps();
        eviction.tick(cache, 1);
        eviction.tick(cache, interval);
        assertEquals(sweeps, StructureTemplateEviction.sweeps());
        eviction.tick(cache, 1 + interval);
        assertEquals(sweeps + 1, StructureTemplateEviction.sweeps());
        assertTrue(cache.containsKey("t"));
        eviction.tick(cache, 1 + interval + StructureTemplateEviction.IDLE_SECONDS);
        assertFalse(cache.containsKey("t"));
    }

    @Test
    void markUsedStampsTheClockAndIgnoresOtherObjects() {
        Fake template = new Fake("m");
        int now = StructureTemplateEviction.advanceClock();
        assertTrue(now >= 1, "0 is reserved for templates not handed out yet");
        StructureTemplateEviction.markUsed(template);
        assertTrue(template.lastUse >= now);
        StructureTemplateEviction.markUsed("not a template");
        StructureTemplateEviction.pin("not a template");
    }

    @Test
    void templatesWithoutTheMixinAreNeverEvicted() {
        Map<String, Optional<StructureTemplate>> vanilla = new ConcurrentHashMap<>();
        StructureTemplate template = StructureTemplate.EMPTY;
        vanilla.put("v", Optional.of(template));
        StructureTemplateEviction<String, StructureTemplate> plain = new StructureTemplateEviction<>();
        assertEquals(0, plain.sweep(vanilla, Integer.MAX_VALUE, 1));
        assertSame(template, vanilla.get("v").orElseThrow());
    }

    @Test
    void concurrentRequestsAlwaysSeeTheHeldInstance() throws Exception {
        int threads = 4;
        Fake first = get("hot", 0);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(threads + 1);
        for (int i = 0; i < threads; i++) {
            Thread t = new Thread(() -> {
                try {
                    for (int n = 0; n < 50_000; n++) {
                        Fake got = get("hot", 0);
                        if (got != first) {
                            failure.compareAndSet(null, new AssertionError("got a different instance"));
                            return;
                        }
                    }
                } catch (Throwable e) {
                    failure.compareAndSet(null, e);
                } finally {
                    done.countDown();
                }
            });
            t.start();
        }
        Thread sweeper = new Thread(() -> {
            try {
                for (int n = 0; n < 20_000; n++) {
                    eviction.sweep(cache, IDLE, IDLE);
                }
            } catch (Throwable e) {
                failure.compareAndSet(null, e);
            } finally {
                done.countDown();
            }
        });
        sweeper.start();
        done.await();
        if (failure.get() != null) {
            fail(failure.get());
        }
        assertEquals(1, fileLoads.get(), "the template file must only be read once");
        assertTrue(StructureTemplateEviction.resurrections() > 0, "the sweeper never evicted the template");
    }
}
