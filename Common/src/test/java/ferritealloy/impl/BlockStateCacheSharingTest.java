package ferritealloy.impl;

import ferritealloy.impl.BlockStateCacheSharing.Interner;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

class BlockStateCacheSharingTest {
    private static final class FakeCache {}

    private static boolean[] sturdy(boolean... values) {
        return values.clone();
    }

    @Test
    void equalFieldsShareTheFirstInstance() {
        Interner<FakeCache> interner = new Interner<>();
        Object shape = new Object();
        FakeCache first = new FakeCache();
        FakeCache second = new FakeCache();
        assertSame(first, interner.intern(shape, false, true, sturdy(true, false, true), first));
        assertSame(first, interner.intern(shape, false, true, sturdy(true, false, true), second));
        assertEquals(1, interner.size());
    }

    @Test
    void anyDifferentFieldKeepsCachesApart() {
        Interner<FakeCache> interner = new Interner<>();
        Object shape = new Object();
        FakeCache base = new FakeCache();
        interner.intern(shape, false, false, sturdy(true, false), base);

        List<FakeCache> others = new ArrayList<>();
        others.add(interner.intern(new Object(), false, false, sturdy(true, false), new FakeCache()));
        others.add(interner.intern(shape, true, false, sturdy(true, false), new FakeCache()));
        others.add(interner.intern(shape, false, true, sturdy(true, false), new FakeCache()));
        others.add(interner.intern(shape, false, false, sturdy(false, true), new FakeCache()));
        others.add(interner.intern(shape, false, false, sturdy(true, false, false), new FakeCache()));
        for (FakeCache other : others) {
            assertNotSame(base, other);
        }
        assertEquals(1 + others.size(), interner.size());
    }

    @Test
    void sameShapeObjectIsEnoughRegardlessOfItsEquals() {
        Object looseA = new Object() {
            @Override public boolean equals(Object o) { return true; }
            @Override public int hashCode() { return 1; }
        };
        Object looseB = new Object() {
            @Override public boolean equals(Object o) { return true; }
            @Override public int hashCode() { return 1; }
        };
        Interner<FakeCache> interner = new Interner<>();
        FakeCache a = new FakeCache();
        FakeCache b = new FakeCache();
        assertSame(a, interner.intern(looseA, false, false, sturdy(true), a));
        assertSame(b, interner.intern(looseB, false, false, sturdy(true), b));
    }

    @Test
    void theInternedArrayIsNeverModifiedByLookups() {
        Interner<FakeCache> interner = new Interner<>();
        Object shape = new Object();
        boolean[] array = sturdy(true, true, false);
        interner.intern(shape, false, false, array, new FakeCache());
        interner.intern(shape, false, false, sturdy(true, true, false), new FakeCache());
        assertArrayEquals(new boolean[]{true, true, false}, array);
    }

    @Test
    void unusedCachesAreNotKeptAlive() throws InterruptedException {
        Interner<FakeCache> interner = new Interner<>();
        Object shape = new Object();
        internAndForget(interner, shape);
        FakeCache replacement = new FakeCache();
        FakeCache result = null;
        for (int i = 0; i < 50 && result != replacement; i++) {
            System.gc();
            Thread.sleep(20);
            result = interner.intern(shape, false, false, sturdy(true), replacement);
        }
        assertSame(replacement, result, "the old cache should have been collected");
    }

    private static void internAndForget(Interner<FakeCache> interner, Object shape) {
        interner.intern(shape, false, false, sturdy(true), new FakeCache());
    }

    @Test
    void concurrentInterningAgreesOnOneInstance() throws Exception {
        Interner<FakeCache> interner = new Interner<>();
        Object shape = new Object();
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Future<FakeCache>> results = new ArrayList<>();
            for (int i = 0; i < 64; i++) {
                results.add(pool.submit(() -> interner.intern(shape, false, true, sturdy(true, false), new FakeCache())));
            }
            FakeCache first = results.get(0).get();
            for (Future<FakeCache> result : results) {
                assertSame(first, result.get());
            }
        } finally {
            pool.shutdownNow();
        }
    }
}
