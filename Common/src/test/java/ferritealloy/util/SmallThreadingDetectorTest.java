package ferritealloy.util;

import ferritealloy.ducks.SmallThreadDetectable;
import net.minecraft.SharedConstants;
import net.minecraft.WorldVersion;
import net.minecraft.server.packs.metadata.pack.PackFormat;
import net.minecraft.util.ThreadingDetector;
import net.minecraft.world.level.storage.DataVersion;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

class SmallThreadingDetectorTest {
    @BeforeAll
    static void setup() {
        var packFormat = new PackFormat(0, 0);
        try {
            SharedConstants.setVersion(new WorldVersion.Simple("test", "test", new DataVersion(0, "dev"), 0, packFormat, packFormat, new Date(0), false));
        } catch (IllegalStateException alreadySet) {
        }
    }

    @Test
    public void testSynchronized() {
        var obj = new OwnedObject();
        var monitor = new Object();
        final int numThreads = 10;
        var barrier = new CyclicBarrier(numThreads);
        Executable acquireAndRelease = () -> {
            for (int i = 0; i < 10; ++i) {
                synchronized (monitor) {
                    SmallThreadingDetector.acquire(obj, "test");
                    SmallThreadingDetector.release(obj);
                }
                barrier.await();
            }
        };
        for (int i = 0; i < numThreads; ++i)
            runOnNewThread(acquireAndRelease);
    }

    @Test
    public void testHandoff() throws InterruptedException {
        var obj = new OwnedObject();
        runOnNewThread(() -> SmallThreadingDetector.acquire(obj, "test")).join();
        SmallThreadingDetector.release(obj);
    }

    @Test
    public void testRace() throws InterruptedException {
        var obj = new OwnedObject();
        AtomicBoolean anyTripped = new AtomicBoolean(false);
        List<Thread> threads = new ArrayList<>(10);
        for (int i = 0; i < 10; ++i)
            threads.add(runOnNewThread(() -> {
                final long start = System.currentTimeMillis();
                while (!anyTripped.get() && System.currentTimeMillis() - start < 1000) {
                    SmallThreadingDetector.acquire(obj, "test");
                    SmallThreadingDetector.release(obj);
                }
            }, $ -> anyTripped.set(true)));
        Thread.sleep(1000);
        for (var thread : threads)
            thread.join();
        Assertions.assertTrue(anyTripped.get());
    }

    @Test
    public void testReleaseNoAcquire() {
        var obj = new OwnedObject();
        SmallThreadingDetector.release(obj);

        ThreadingDetector detec = new ThreadingDetector("test");
        detec.checkAndUnlock();
    }

    @Test
    public void testDoubleAcquire() throws InterruptedException {
        var obj = new OwnedObject();
        SmallThreadingDetector.acquire(obj, "Test");
        long start = System.nanoTime();
        var error = Assertions.assertThrows(
                IllegalStateException.class, () -> SmallThreadingDetector.acquire(obj, "Test")
        );
        Assertions.assertTrue(System.nanoTime() - start < 1_000_000_000L, "re-entrant acquire must fail fast");
        Assertions.assertTrue(error.getMessage().contains("Re-entrant access to Test"), error.getMessage());

        AtomicBoolean locked = new AtomicBoolean(false);
        runOnNewThread(() -> {
            ThreadingDetector detec = new ThreadingDetector("test");
            detec.checkAndLock();
            detec.checkAndLock();
            locked.set(true);
        });
        Thread.sleep(1000);
        Assertions.assertFalse(locked.get());
    }

    @Test
    public void testReentrantFailureKeepsObjectUsable() throws InterruptedException {
        var obj = new OwnedObject();
        SmallThreadingDetector.acquire(obj, "Test");
        Assertions.assertThrows(IllegalStateException.class, () -> SmallThreadingDetector.acquire(obj, "Test"));
        Assertions.assertEquals(SmallThreadDetectable.LOCKED, obj.ferritealloy$getState());
        SmallThreadingDetector.release(obj);
        Assertions.assertEquals(SmallThreadDetectable.UNLOCKED, obj.ferritealloy$getState());
        Assertions.assertNull(obj.ferritealloy$getOwner(), "release must forget the owner");

        AtomicBoolean ok = new AtomicBoolean(false);
        runOnNewThread(() -> {
            SmallThreadingDetector.acquire(obj, "Test");
            SmallThreadingDetector.release(obj);
            ok.set(true);
        }).join();
        Assertions.assertTrue(ok.get());
    }

    @Test
    public void testAcquireAgainAfterHandoffRelease() throws InterruptedException {
        var obj = new OwnedObject();
        SmallThreadingDetector.acquire(obj, "Test");
        Assertions.assertSame(Thread.currentThread(), obj.ferritealloy$getOwner());
        runOnNewThread(() -> SmallThreadingDetector.release(obj)).join();
        SmallThreadingDetector.acquire(obj, "Test");
        SmallThreadingDetector.release(obj);
        Assertions.assertEquals(SmallThreadDetectable.UNLOCKED, obj.ferritealloy$getState());
    }

    @Test
    public void testOtherThreadStillGetsTheRaceCrash() throws Exception {
        var obj = new OwnedObject();
        SmallThreadingDetector.acquire(obj, "Test");
        var acquireError = new java.util.concurrent.atomic.AtomicReference<Throwable>();
        Thread other = runOnNewThread(() -> SmallThreadingDetector.acquire(obj, "Test"), acquireError::set);
        while (obj.stateUnsynchronized() != SmallThreadDetectable.CRASHING) {
            Thread.onSpinWait();
        }
        Assertions.assertThrows(RuntimeException.class, () -> SmallThreadingDetector.release(obj));
        other.join(10_000);
        Assertions.assertNotNull(acquireError.get());
        Assertions.assertFalse(acquireError.get() instanceof IllegalStateException, "not the re-entrant error");
    }

    private static Thread runOnNewThread(Executable toRun) {
        return runOnNewThread(toRun, Throwable::printStackTrace);
    }

    private static Thread runOnNewThread(Executable toRun, Consumer<Throwable> onXCP) {
        var thread = new Thread(() -> {
            try {
                toRun.execute();
            } catch (Throwable e) {
                onXCP.accept(e);
            }
        });
        thread.start();
        return thread;
    }

    @Test
    public void testLockTokenEncoding() {
        var obj = new OwnedObject();
        Assertions.assertEquals(SmallThreadDetectable.UNLOCKED, obj.ferritealloy$getState());
        Assertions.assertNull(obj.ferritealloy$getOwner());
        SmallThreadingDetector.acquire(obj, "Test");
        Assertions.assertEquals(SmallThreadDetectable.LOCKED, obj.ferritealloy$getState());
        Assertions.assertSame(Thread.currentThread(), obj.ferritealloy$getOwner());
        Assertions.assertSame(LockTokens.lockedByCurrentThread(), obj.ferritealloy$getLockToken());
        SmallThreadingDetector.release(obj);
        Assertions.assertNull(obj.ferritealloy$getLockToken());
        Assertions.assertEquals(SmallThreadDetectable.CRASHING, LockTokens.state(LockTokens.CRASHING));
        Assertions.assertNull(LockTokens.owner(LockTokens.CRASHING));
    }

    public static class OwnedObject implements SmallThreadDetectable {
        private volatile ThreadingDetector token;

        byte stateUnsynchronized() {
            return LockTokens.state(token);
        }

        @Override
        public ThreadingDetector ferritealloy$getLockToken() {
            return token;
        }

        @Override
        public void ferritealloy$setLockToken(ThreadingDetector token) {
            this.token = token;
        }
    }
}
