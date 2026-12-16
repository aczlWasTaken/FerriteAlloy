package ferritealloy.util;

import ferritealloy.ducks.SmallThreadDetectable;
import net.minecraft.util.ThreadingDetector;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.BooleanSupplier;

@SuppressWarnings("SynchronizationOnLocalVariableOrMethodParameter")
public class SmallThreadingDetector {
    public static void acquire(SmallThreadDetectable obj, String name) {
        byte oldState;
        boolean reentrant = false;
        synchronized (obj) {
            oldState = obj.ferritealloy$getState();
            if (oldState == SmallThreadDetectable.UNLOCKED) {
                obj.ferritealloy$setLockToken(LockTokens.lockedByCurrentThread());
                return;
            } else if (oldState == SmallThreadDetectable.LOCKED) {
                if (obj.ferritealloy$getOwner() == Thread.currentThread()) {
                    reentrant = true;
                } else {
                    GlobalCrashHandler.startCrash(obj, name);
                    obj.ferritealloy$setLockToken(LockTokens.CRASHING);
                }
            }
        }
        if (reentrant) {
            throw reentrantAcquire(name);
        } else if (oldState == SmallThreadDetectable.LOCKED) {
            GlobalCrashHandler.crashAcquire(obj);
        } else {
            GlobalCrashHandler.crashBystander(obj);
        }
    }

    public static void release(SmallThreadDetectable obj) {
        byte oldState;
        synchronized (obj) {
            oldState = obj.ferritealloy$getState();
            if (oldState == SmallThreadDetectable.LOCKED) {
                obj.ferritealloy$setLockToken(null);
                return;
            }
        }
        if (oldState == SmallThreadDetectable.CRASHING) {
            GlobalCrashHandler.crashRelease(obj);
        }
    }

    static IllegalStateException reentrantAcquire(String name) {
        return new IllegalStateException(
                "Re-entrant access to " + name + " on thread '" + Thread.currentThread().getName() + "': this thread"
                        + " acquired it earlier and has not released it yet (or handed it to another thread that"
                        + " still holds it). Vanilla Minecraft would wait forever here (deadlock), so FerriteAlloy"
                        + " throws instead. This is a bug in the calling code, usually a mod that writes to a chunk"
                        + " section through a locking method (for example Level.setBlock, or"
                        + " LevelChunkSection.setBlockState with locking) while it already holds that section through"
                        + " BulkSectionAccess or PalettedContainer.acquire(). The stack trace below shows the caller."
        );
    }

    private static class GlobalCrashHandler {
        private static final Object MONITOR = new Object();
        private static final Map<SmallThreadDetectable, CrashingState> ACTIVE_CRASHES = new IdentityHashMap<>();

        private static void startCrash(SmallThreadDetectable owner, String name) {
            synchronized (MONITOR) {
                ACTIVE_CRASHES.put(owner, new CrashingState(name, owner));
            }
        }

        private static void crashAcquire(SmallThreadDetectable owner) {
            var state = getAndWait(owner, ThreadRole.ACQUIRE);
            throw state.exceptionOrInterrupted();
        }

        private static void crashRelease(SmallThreadDetectable owner) {
            var state = getAndWait(owner, ThreadRole.RELEASE);
            throw state.exceptionOrInterrupted();
        }

        private static void crashBystander(SmallThreadDetectable owner) {
            var state = getAndWait(owner, ThreadRole.BYSTANDER);
            try {
                Thread.sleep(1000);
            } catch (InterruptedException x) {
                Thread.currentThread().interrupt();
            }
            throw new RuntimeException(
                    "Bystander to crash of type " + state.name + " on threads " + state.releaseThread + ", " + state.acquireThread
            );
        }

        private static CrashingState getAndWait(SmallThreadDetectable owner, ThreadRole role) {
            CrashingState result;
            synchronized (MONITOR) {
                result = Objects.requireNonNull(ACTIVE_CRASHES.get(owner));
            }
            result.waitUntilReady(role);
            return result;
        }
    }

    private static class CrashingState {
        final String name;
        final SmallThreadDetectable owner;
        Thread acquireThread;
        Thread releaseThread;
        RuntimeException mainException;

        private CrashingState(String name, SmallThreadDetectable owner) {
            this.name = name;
            this.owner = owner;
        }

        synchronized RuntimeException exceptionOrInterrupted() {
            if (mainException != null) {
                return mainException;
            }
            return new IllegalStateException("Interrupted while preparing the threading crash for " + name);
        }

        public synchronized void waitUntilReady(ThreadRole role) {
            if (role == ThreadRole.ACQUIRE) {
                acquireThread = Thread.currentThread();
            } else if (role == ThreadRole.RELEASE) {
                releaseThread = Thread.currentThread();
            }
            notifyAll();
            try {
                waitUntilOrCrash(() -> acquireThread != null && releaseThread != null);
                if (role == ThreadRole.ACQUIRE) {
                    mainException = ThreadingDetector.makeThreadingException(name, releaseThread);
                    notifyAll();
                } else {
                    waitUntilOrCrash(() -> mainException != null);
                }
            } catch (InterruptedException x) {
                Thread.currentThread().interrupt();
            }
        }

        private synchronized void waitUntilOrCrash(BooleanSupplier isReady) throws InterruptedException {
            final long maxTotalTime = 10_000;
            final var start = System.currentTimeMillis();
            while (!isReady.getAsBoolean()) {
                if (System.currentTimeMillis() - start > 6 * maxTotalTime) {
                    throw new RuntimeException(
                            "Threading detector: " + name + " was accessed while locked, and the other thread"
                                    + " involved did not show up within 60 seconds (acquire thread: " + acquireThread
                                    + ", release thread: " + releaseThread + "). Usually the holder never released"
                                    + " it (a missing release() call), or it was handed to the thread that is now"
                                    + " acquiring it again; vanilla would wait forever here."
                                    + " Owner: " + this.owner + " (ID hash: " + System.identityHashCode(this.owner) + ")"
                                    + ", time: " + System.currentTimeMillis()
                    );
                }
                this.wait(maxTotalTime);
            }
        }
    }

    private enum ThreadRole {
        ACQUIRE, RELEASE, BYSTANDER
    }
}
