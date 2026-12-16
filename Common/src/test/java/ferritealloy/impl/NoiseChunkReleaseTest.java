package ferritealloy.impl;

import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.junit.jupiter.api.Test;
import sun.misc.Unsafe;

import java.lang.reflect.Field;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.*;

public class NoiseChunkReleaseTest {
    private static final class CountingHolder implements NoiseChunkRelease.Holder {
        final AtomicInteger releases = new AtomicInteger();

        @Override
        public void ferritealloy$releaseNoiseChunk() {
            releases.incrementAndGet();
        }
    }

    private static final BooleanSupplier NO_BLENDING = () -> false;
    private static final BooleanSupplier BLENDING = () -> true;

    @Test
    void afterBiomesReleasesRightAwayAndReturnsTheSameFutureWhenDone() {
        CountingHolder chunk = new CountingHolder();
        CompletableFuture<Object> step = CompletableFuture.completedFuture(chunk);
        long before = NoiseChunkRelease.biomesReleased();
        assertSame(step, NoiseChunkRelease.afterBiomes(step, chunk, NO_BLENDING));
        assertEquals(1, chunk.releases.get());
        assertEquals(before + 1, NoiseChunkRelease.biomesReleased());
    }

    @Test
    void afterBiomesReleasesBeforeDownstreamStepsSeeTheResult() {
        CountingHolder chunk = new CountingHolder();
        CompletableFuture<Object> step = new CompletableFuture<>();
        CompletableFuture<Object> next = NoiseChunkRelease.afterBiomes(step, chunk, NO_BLENDING);
        assertNotSame(step, next);
        AtomicInteger releasedWhenNextRan = new AtomicInteger(-1);
        next.thenAccept(r -> releasedWhenNextRan.set(chunk.releases.get()));
        assertEquals(0, chunk.releases.get(), "released before the biomes step finished");
        step.complete(chunk);
        assertEquals(1, releasedWhenNextRan.get(), "the next step must run after the release");
        assertSame(chunk, next.join());
    }

    @Test
    void afterBiomesKeepsChunksThatMayBlendAndCountsThem() {
        CountingHolder near = new CountingHolder();
        long released = NoiseChunkRelease.biomesReleased();
        long kept = NoiseChunkRelease.biomesKeptBlending();
        NoiseChunkRelease.afterBiomes(CompletableFuture.completedFuture(near), near, BLENDING);
        CompletableFuture<Object> running = new CompletableFuture<>();
        CompletableFuture<Object> next = NoiseChunkRelease.afterBiomes(running, near, BLENDING);
        running.complete(near);
        assertSame(near, next.join());
        assertEquals(0, near.releases.get(), "a chunk near old chunks keeps the noise chunk vanilla gave it");
        assertEquals(kept + 2, NoiseChunkRelease.biomesKeptBlending());
        assertEquals(released, NoiseChunkRelease.biomesReleased());
    }

    @Test
    void afterBiomesAsksOnlyOnceTheStepIsDoneAndKeepsWhenUnsure() {
        CountingHolder chunk = new CountingHolder();
        AtomicInteger asked = new AtomicInteger();
        CompletableFuture<Object> step = new CompletableFuture<>();
        CompletableFuture<Object> next = NoiseChunkRelease.afterBiomes(step, chunk, () -> {
            asked.incrementAndGet();
            throw new IllegalStateException("region data unavailable");
        });
        assertEquals(0, asked.get());
        step.complete(chunk);
        assertSame(chunk, next.join(), "an exception while asking must not fail the step");
        assertEquals(1, asked.get());
        assertEquals(0, chunk.releases.get(), "when it can't tell, the noise chunk stays");
    }

    @Test
    void afterBiomesPassesFailuresAndForeignChunksOn() {
        CountingHolder failed = new CountingHolder();
        CompletableFuture<Object> step = new CompletableFuture<>();
        CompletableFuture<Object> next = NoiseChunkRelease.afterBiomes(step, failed, NO_BLENDING);
        step.completeExceptionally(new RuntimeException("boom"));
        assertTrue(next.isCompletedExceptionally());
        CompletableFuture<Object> failedEarly = CompletableFuture.failedFuture(new RuntimeException("boom"));
        assertSame(failedEarly, NoiseChunkRelease.afterBiomes(failedEarly, failed, NO_BLENDING));
        assertEquals(0, failed.releases.get());

        assertNull(NoiseChunkRelease.afterBiomes(null, failed, NO_BLENDING));
        CompletableFuture<Object> plain = CompletableFuture.completedFuture(null);
        assertSame(plain, NoiseChunkRelease.afterBiomes(plain, new Object(), NO_BLENDING));
    }

    @Test
    void blendingRangeMatchesTheGamesOwn() throws Exception {
        Field range = Blender.class.getDeclaredField("HEIGHT_BLENDING_RANGE_CHUNKS");
        range.setAccessible(true);
        assertEquals(range.getInt(null), NoiseChunkRelease.BLENDING_RANGE_CHUNKS,
                "Blender.of's gate range changed: update NoiseChunkRelease.BLENDING_RANGE_CHUNKS");
    }

    @Test
    void releasesRightAwayWhenTheStepHasFinished() {
        CountingHolder chunk = new CountingHolder();
        NoiseChunkRelease.afterCarvers(CompletableFuture.completedFuture(chunk), chunk);
        assertEquals(1, chunk.releases.get());
    }

    @Test
    void waitsForAStepThatIsStillRunning() {
        CountingHolder chunk = new CountingHolder();
        CompletableFuture<Object> step = new CompletableFuture<>();
        NoiseChunkRelease.afterCarvers(step, chunk);
        assertEquals(0, chunk.releases.get(), "released before the carvers step finished");
        step.complete(chunk);
        assertEquals(1, chunk.releases.get());
    }

    @Test
    void keepsTheNoiseChunkWhenTheStepFails() {
        CountingHolder failedEarly = new CountingHolder();
        NoiseChunkRelease.afterCarvers(CompletableFuture.failedFuture(new RuntimeException("boom")), failedEarly);
        assertEquals(0, failedEarly.releases.get());

        CountingHolder failedLater = new CountingHolder();
        CompletableFuture<Object> step = new CompletableFuture<>();
        NoiseChunkRelease.afterCarvers(step, failedLater);
        step.completeExceptionally(new RuntimeException("boom"));
        assertEquals(0, failedLater.releases.get());

        CountingHolder cancelled = new CountingHolder();
        CompletableFuture<Object> cancelledStep = new CompletableFuture<>();
        cancelledStep.cancel(false);
        NoiseChunkRelease.afterCarvers(cancelledStep, cancelled);
        assertEquals(0, cancelled.releases.get());
    }

    @Test
    void ignoresChunksWithoutTheMixinAndMissingResults() {
        assertDoesNotThrow(() -> NoiseChunkRelease.afterCarvers(CompletableFuture.completedFuture(null), new Object()));
        CountingHolder chunk = new CountingHolder();
        NoiseChunkRelease.afterCarvers(null, chunk);
        assertEquals(0, chunk.releases.get());
    }

    @Test
    void vanillaRebuildsANoiseChunkAfterTheFieldIsCleared() throws Exception {
        Unsafe unsafe = unsafe();
        ProtoChunk chunk = (ProtoChunk) unsafe.allocateInstance(ProtoChunk.class);
        NoiseChunk first = (NoiseChunk) unsafe.allocateInstance(NoiseChunk.class);
        NoiseChunk second = (NoiseChunk) unsafe.allocateInstance(NoiseChunk.class);
        AtomicInteger builds = new AtomicInteger();

        assertSame(first, chunk.getOrCreateNoiseChunk(c -> { builds.incrementAndGet(); return first; }));
        assertSame(first, chunk.getOrCreateNoiseChunk(c -> { builds.incrementAndGet(); return second; }));
        assertEquals(1, builds.get(), "vanilla keeps the noise chunk once built");

        Field field = ChunkAccess.class.getDeclaredField("noiseChunk");
        field.setAccessible(true);
        field.set(chunk, null);

        assertSame(second, chunk.getOrCreateNoiseChunk(c -> { builds.incrementAndGet(); return second; }));
        assertEquals(2, builds.get(), "a released noise chunk is rebuilt on the next request");
    }

    private static Unsafe unsafe() throws ReflectiveOperationException {
        Field f = Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        return (Unsafe) f.get(null);
    }
}
