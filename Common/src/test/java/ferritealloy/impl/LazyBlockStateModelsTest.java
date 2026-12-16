package ferritealloy.impl;

import ferritealloy.ducks.QuadInterner;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.junit.jupiter.api.Test;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.*;

public class LazyBlockStateModelsTest {
    private static final class CountingBake implements BiFunction<String, String, String> {
        final Map<String, AtomicInteger> calls = new ConcurrentHashMap<>();

        @Override
        public String apply(String key, String unbaked) {
            calls.computeIfAbsent(key, k -> new AtomicInteger()).incrementAndGet();
            return unbaked.equals("broken") ? null : "baked " + unbaked;
        }

        int calls(String key) {
            AtomicInteger count = calls.get(key);
            return count == null ? 0 : count.get();
        }
    }

    private static Map<String, String> definitions() {
        Map<String, String> unbaked = new IdentityHashMap<>();
        unbaked.put("stone", "cube");
        unbaked.put("stairs", "stairs");
        unbaked.put("bad", "broken");
        return unbaked;
    }

    private static LazyBlockStateModels<String, String, String> lazy(CountingBake bake, Runnable onLoaded) {
        return LazyBlockStateModels.pending(definitions(), onLoaded).bakeLazily(bake);
    }

    @Test
    public void bakesOnFirstLookupOnly() {
        CountingBake bake = new CountingBake();
        LazyBlockStateModels<String, String, String> map = lazy(bake, () -> {});
        assertEquals(0, bake.calls.size(), "nothing is baked up front");
        String first = map.get("stone");
        assertEquals("baked cube", first);
        assertSame(first, map.get("stone"));
        assertSame(first, map.getOrDefault("stone", "missing"));
        assertEquals(1, bake.calls("stone"));
        assertEquals(0, bake.calls("stairs"));
        assertEquals(1, map.bakedCount());
        assertEquals(3, map.definitions());
    }

    @Test
    public void unknownKeysAreNotBakedAndFallBack() {
        CountingBake bake = new CountingBake();
        LazyBlockStateModels<String, String, String> map = lazy(bake, () -> {});
        assertNull(map.get("air"));
        assertNull(map.get(null));
        assertEquals("missing", map.getOrDefault("air", "missing"));
        assertFalse(map.containsKey("air"));
        assertFalse(map.hasModel(null));
        assertTrue(bake.calls.isEmpty());
    }

    @Test
    public void failedBakeActsLikeAnAbsentModelAndIsNotRetried() {
        CountingBake bake = new CountingBake();
        LazyBlockStateModels<String, String, String> map = lazy(bake, () -> {});
        assertEquals("missing", map.getOrDefault("bad", "missing"));
        assertNull(map.get("bad"));
        assertEquals(1, bake.calls("bad"));
        assertTrue(map.containsKey("bad"), "the state has a definition, as in vanilla's unbaked map");
        assertTrue(map.entrySet().isEmpty(), "failed bakes are not visible as entries");
    }

    @Test
    public void exceptionFromTheBakeFunctionCountsAsAFailedBake() {
        Map<String, String> unbaked = Map.of("thrower", "x");
        BiFunction<String, String, String> bake = (key, value) -> {
            throw new IllegalStateException("a model modifier failed");
        };
        LazyBlockStateModels<String, String, String> map = LazyBlockStateModels.pending(unbaked, () -> {})
                .bakeLazily(bake);
        assertEquals("missing", map.getOrDefault("thrower", "missing"));
        assertNull(map.get("thrower"));
    }

    @Test
    public void viewsShowOnlyBakedModelsAndNeverBake() {
        CountingBake bake = new CountingBake();
        LazyBlockStateModels<String, String, String> map = lazy(bake, () -> {});
        assertTrue(map.isEmpty());
        map.get("stairs");
        map.get("bad");
        Map<String, String> copy = new HashMap<>();
        map.forEach(copy::put);
        assertEquals(Map.of("stairs", "baked stairs"), copy);
        assertEquals(1, map.size());
        assertEquals(1, map.entrySet().size());
        assertEquals(0, bake.calls("stone"), "iterating must not bake");
    }

    @Test
    public void putReplacesAndRemoveRebakes() {
        CountingBake bake = new CountingBake();
        LazyBlockStateModels<String, String, String> map = lazy(bake, () -> {});
        map.put("stone", "replaced by a mod");
        assertEquals("replaced by a mod", map.get("stone"));
        assertEquals(0, bake.calls("stone"));
        assertEquals("replaced by a mod", map.remove("stone"));
        assertEquals("baked cube", map.get("stone"));
        assertEquals(1, bake.calls("stone"));
    }

    @Test
    public void finishLoadingRunsItsCallbackOnce() {
        AtomicInteger runs = new AtomicInteger();
        LazyBlockStateModels<String, String, String> map = lazy(new CountingBake(), runs::incrementAndGet);
        assertFalse(map.isLoaded());
        map.finishLoading();
        map.finishLoading();
        assertTrue(map.isLoaded());
        assertEquals(1, runs.get());
    }

    @Test
    public void countersTrackBakesAfterLoading() {
        long baked = LazyBlockStateModels.baked();
        long after = LazyBlockStateModels.bakedAfterLoading();
        long failed = LazyBlockStateModels.failedBakes();
        long deferred = LazyBlockStateModels.deferred();
        LazyBlockStateModels<String, String, String> map = lazy(new CountingBake(), () -> {});
        assertEquals(deferred + 3, LazyBlockStateModels.deferred());
        map.get("stone");
        map.finishLoading();
        map.get("stairs");
        map.get("stairs");
        map.get("bad");
        assertEquals(baked + 2, LazyBlockStateModels.baked());
        assertEquals(after + 1, LazyBlockStateModels.bakedAfterLoading());
        assertEquals(failed + 1, LazyBlockStateModels.failedBakes());
    }

    @Test
    public void concurrentLookupsAllGetTheStoredModel() throws Exception {
        Map<String, String> unbaked = new HashMap<>();
        for (int i = 0; i < 64; i++) {
            unbaked.put("state" + i, "model" + i);
        }
        BiFunction<String, String, Object> bake = (key, value) -> new Object();
        LazyBlockStateModels<String, String, Object> map = LazyBlockStateModels.pending(unbaked, () -> {})
                .bakeLazily(bake);
        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            CyclicBarrier start = new CyclicBarrier(threads);
            List<Future<List<Object>>> results = new ArrayList<>();
            for (int t = 0; t < threads; t++) {
                results.add(pool.submit(() -> {
                    start.await();
                    List<Object> seen = new ArrayList<>();
                    for (int i = 0; i < 64; i++) {
                        seen.add(map.get("state" + i));
                    }
                    return seen;
                }));
            }
            List<Object> first = results.get(0).get(10, TimeUnit.SECONDS);
            for (Future<List<Object>> result : results) {
                List<Object> seen = result.get(10, TimeUnit.SECONDS);
                for (int i = 0; i < 64; i++) {
                    assertSame(first.get(i), seen.get(i));
                    assertSame(map.get("state" + i), seen.get(i));
                }
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    public void pendingMarkerBehavesLikeTheUnbakedMap() {
        Map<String, String> unbaked = definitions();
        Map<String, String> pending = LazyBlockStateModels.pending(unbaked, () -> {});
        assertEquals(unbaked.size(), pending.size());
        assertEquals(new HashMap<>(unbaked), new HashMap<>(pending));
        assertEquals("cube", pending.get("stone"));
    }

    private static final class LoadingInterner implements ModelBaker.Interner, QuadInterner {
        final Map<Vector3fc, Vector3fc> vectors = new HashMap<>();
        final Map<BakedQuad, BakedQuad> quads = new HashMap<>();

        @Override
        public Vector3fc vector(Vector3fc vector) {
            return vectors.computeIfAbsent(vector, v -> v);
        }

        @Override
        public BakedQuad.MaterialInfo materialInfo(BakedQuad.MaterialInfo material) {
            return material;
        }

        @Override
        public BakedQuad ferritealloy$internQuad(BakedQuad quad) {
            return quads.computeIfAbsent(quad, q -> q);
        }
    }

    private static BakedQuad quad() {
        BakedQuad.MaterialInfo material = new BakedQuad.MaterialInfo(null, ChunkSectionLayer.SOLID, null, null, null, -1, null, 0);
        return new BakedQuad(new Vector3f(0, 0, 0), new Vector3f(0, 1, 0), new Vector3f(1, 1, 0),
                new Vector3f(1, 0, 0), 1L, 2L, 3L, 4L, Direction.UP, material);
    }

    @Test
    public void internerForwardsWhileLoading() {
        LoadingInterner loading = new LoadingInterner();
        LazyModelInterner interner = new LazyModelInterner(loading);
        Vector3fc first = interner.vector(new Vector3f(1, 2, 3));
        assertSame(first, interner.vector(new Vector3f(1, 2, 3)));
        assertSame(first, loading.vectors.get(new Vector3f(1, 2, 3)));
        BakedQuad quad = quad();
        assertSame(quad, interner.ferritealloy$internQuad(quad));
        assertSame(quad, interner.ferritealloy$internQuad(quad()), "whole quads are shared while loading");
        assertTrue(interner.isLoading());
    }

    @Test
    public void internerUsesFreshTablesAfterLoading() {
        LoadingInterner loading = new LoadingInterner();
        LazyModelInterner interner = new LazyModelInterner(loading);
        Vector3fc during = interner.vector(new Vector3f(1, 2, 3));
        interner.finishLoading();
        assertFalse(interner.isLoading());
        Vector3fc after = interner.vector(new Vector3f(1, 2, 3));
        assertNotSame(during, after, "the loading-time table is no longer used");
        assertSame(after, interner.vector(new Vector3f(1, 2, 3)), "later bakes still share vectors");
        BakedQuad.MaterialInfo material = new BakedQuad.MaterialInfo(null, ChunkSectionLayer.SOLID, null, null, null, 0, null, 0);
        assertSame(material, interner.materialInfo(material));
        assertSame(material, interner.materialInfo(
                new BakedQuad.MaterialInfo(null, ChunkSectionLayer.SOLID, null, null, null, 0, null, 0)));
        BakedQuad quad = quad();
        assertSame(quad, interner.ferritealloy$internQuad(quad));
        assertNotSame(quad, interner.ferritealloy$internQuad(quad()), "whole quads are no longer interned");
        assertEquals(1, loading.vectors.size(), "nothing is added to the loading-time table after loading");
    }
}
