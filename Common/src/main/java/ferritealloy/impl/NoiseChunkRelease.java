package ferritealloy.impl;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;

public final class NoiseChunkRelease {
    public interface Holder {
        void ferritealloy$releaseNoiseChunk();
    }

    public static final int BLENDING_RANGE_CHUNKS = 7;

    private static final AtomicLong BIOMES_RELEASED = new AtomicLong();
    private static final AtomicLong BIOMES_KEPT_BLENDING = new AtomicLong();

    private NoiseChunkRelease() {}

    public static void afterCarvers(@Nullable CompletableFuture<?> step, Object chunk) {
        if (step == null || !(chunk instanceof Holder holder)) {
            return;
        }
        if (step.isDone()) {
            if (!step.isCompletedExceptionally()) {
                holder.ferritealloy$releaseNoiseChunk();
            }
        } else {
            step.thenRun(holder::ferritealloy$releaseNoiseChunk);
        }
    }

    public static long biomesReleased() {
        return BIOMES_RELEASED.get();
    }

    public static long biomesKeptBlending() {
        return BIOMES_KEPT_BLENDING.get();
    }

    private static void releaseAfterBiomes(Holder holder, BooleanSupplier mayBlend) {
        boolean keep;
        try {
            keep = mayBlend.getAsBoolean();
        } catch (RuntimeException e) {
            keep = true;
        }
        if (keep) {
            BIOMES_KEPT_BLENDING.incrementAndGet();
        } else {
            holder.ferritealloy$releaseNoiseChunk();
            BIOMES_RELEASED.incrementAndGet();
        }
    }

    public static <T> CompletableFuture<T> afterBiomes(
            @Nullable CompletableFuture<T> step, Object chunk, BooleanSupplier mayBlend
    ) {
        if (step == null || !(chunk instanceof Holder holder)) {
            return step;
        }
        if (step.isDone()) {
            if (!step.isCompletedExceptionally()) {
                releaseAfterBiomes(holder, mayBlend);
            }
            return step;
        }
        return step.thenApply(result -> {
            releaseAfterBiomes(holder, mayBlend);
            return result;
        });
    }

    public static CompletableFuture<ChunkAccess> afterBiomes(
            @Nullable CompletableFuture<ChunkAccess> step, ChunkAccess chunk, ServerLevel level
    ) {
        return afterBiomes(step, chunk, () ->
                level.getChunkSource().chunkMap.isOldChunkAround(chunk.getPos(), BLENDING_RANGE_CHUNKS));
    }
}
