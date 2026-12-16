package ferritealloy.impl;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

public class StructureTemplateBlocksTest {
    private static final AtomicInteger NEXT_STATE = new AtomicInteger();

    @BeforeAll
    public static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static BlockState state() {
        return Block.BLOCK_STATE_REGISTRY.byId(NEXT_STATE.getAndIncrement() % Block.BLOCK_STATE_REGISTRY.size());
    }

    @Test
    public void sharesEqualPositions() {
        BlockPos first = StructureTemplateBlocks.sharePosition(new BlockPos(3, 70_001, 5));
        BlockPos second = StructureTemplateBlocks.sharePosition(new BlockPos(3, 70_001, 5));
        assertSame(first, second);
        assertEquals(new BlockPos(3, 70_001, 5), second);
    }

    @Test
    public void neverCachesMutablePositions() {
        BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos(1, 70_002, 1);
        assertSame(mutable, StructureTemplateBlocks.sharePosition(mutable));
        mutable.set(9, 9, 9);
        assertEquals(new BlockPos(1, 70_002, 1), StructureTemplateBlocks.sharePosition(new BlockPos(1, 70_002, 1)));
    }

    @Test
    public void sharesEqualBlocksOnly() {
        BlockState stone = state();
        BlockState dirt = state();
        StructureBlockInfo first = StructureTemplateBlocks.share(new StructureBlockInfo(new BlockPos(2, 70_003, 2), stone, null));
        assertSame(first, StructureTemplateBlocks.share(new StructureBlockInfo(new BlockPos(2, 70_003, 2), stone, null)));
        StructureBlockInfo otherState = new StructureBlockInfo(new BlockPos(2, 70_003, 2), dirt, null);
        assertSame(otherState, StructureTemplateBlocks.share(otherState));
        StructureBlockInfo otherPos = new StructureBlockInfo(new BlockPos(2, 70_004, 2), stone, null);
        assertSame(otherPos, StructureTemplateBlocks.share(otherPos));
    }

    @Test
    public void neverSharesBlocksWithBlockEntityData() {
        BlockState chest = state();
        CompoundTag tag = new CompoundTag();
        StructureBlockInfo first = new StructureBlockInfo(new BlockPos(4, 70_005, 4), chest, tag);
        StructureBlockInfo second = new StructureBlockInfo(new BlockPos(4, 70_005, 4), chest, tag.copy());
        assertSame(first, StructureTemplateBlocks.share(first));
        assertSame(second, StructureTemplateBlocks.share(second));
        StructureBlockInfo plain = new StructureBlockInfo(new BlockPos(4, 70_005, 4), chest, null);
        assertNull(StructureTemplateBlocks.share(plain).nbt());
    }

    @Test
    public void alwaysReturnsEqualValuesEvenWithCollisions() {
        Random random = new Random(42);
        BlockState[] states = {state(), state(), state()};
        for (int i = 0; i < 200_000; i++) {
            BlockPos pos = new BlockPos(random.nextInt(96) - 48, random.nextInt(96) - 48, random.nextInt(96) - 48);
            assertEquals(pos, StructureTemplateBlocks.sharePosition(pos));
            StructureBlockInfo info = new StructureBlockInfo(pos, states[random.nextInt(3)], null);
            assertEquals(info, StructureTemplateBlocks.share(info));
        }
    }

    @Test
    public void internsEveryPositionInRangeExactly() {
        List<BlockPos> first = new ArrayList<>();
        for (int x = 0; x < 128; x += 3) {
            for (int z = 0; z < 128; z += 5) {
                first.add(StructureTemplateBlocks.internPosition(new BlockPos(x, 100, z)));
            }
        }
        int i = 0;
        for (int x = 0; x < 128; x += 3) {
            for (int z = 0; z < 128; z += 5) {
                BlockPos again = StructureTemplateBlocks.internPosition(new BlockPos(x, 100, z));
                assertSame(first.get(i++), again, "position " + x + " 100 " + z);
                assertEquals(new BlockPos(x, 100, z), again);
            }
        }
    }

    @Test
    public void positionsOutsideTheTableStillWork() {
        for (BlockPos pos : List.of(new BlockPos(-1, 101, 0), new BlockPos(128, 101, 0), new BlockPos(0, 101, 1_000),
                new BlockPos(0, -101, 0))) {
            assertEquals(pos, StructureTemplateBlocks.internPosition(pos));
            assertSame(StructureTemplateBlocks.internPosition(pos), StructureTemplateBlocks.internPosition(new BlockPos(pos.getX(), pos.getY(), pos.getZ())));
        }
        BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos(1, 102, 1);
        assertSame(mutable, StructureTemplateBlocks.internPosition(mutable));
        mutable.set(9, 9, 9);
        assertEquals(new BlockPos(1, 102, 1), StructureTemplateBlocks.internPosition(new BlockPos(1, 102, 1)));
    }

    @Test
    public void internedBlocksKeepTheirPositionCanonical() {
        BlockState a = state();
        BlockState b = state();
        BlockPos pos = StructureTemplateBlocks.internPosition(new BlockPos(7, 103, 7));
        StructureBlockInfo first = StructureTemplateBlocks.internBlock(new StructureBlockInfo(pos, a, null));
        assertSame(pos, first.pos());
        assertSame(pos, StructureTemplateBlocks.internPosition(new BlockPos(7, 103, 7)));
        assertSame(first, StructureTemplateBlocks.internBlock(new StructureBlockInfo(pos, a, null)));
        StructureBlockInfo other = StructureTemplateBlocks.internBlock(new StructureBlockInfo(pos, b, null));
        assertSame(b, other.state());
        assertSame(pos, StructureTemplateBlocks.internPosition(new BlockPos(7, 103, 7)));
        assertSame(other, StructureTemplateBlocks.internBlock(new StructureBlockInfo(pos, b, null)));
        CompoundTag tag = new CompoundTag();
        StructureBlockInfo tagged = new StructureBlockInfo(pos, a, tag);
        assertSame(tagged, StructureTemplateBlocks.internBlock(tagged));
        assertNull(StructureTemplateBlocks.internBlock(new StructureBlockInfo(pos, a, null)).nbt());
        StructureBlockInfo stray = new StructureBlockInfo(new BlockPos(7, 103, 7), state(), null);
        assertEquals(stray, StructureTemplateBlocks.internBlock(stray));
        assertSame(pos, StructureTemplateBlocks.internPosition(new BlockPos(7, 103, 7)));
    }

    @Test
    public void concurrentInterningAgreesOnOnePosition() throws InterruptedException {
        AtomicReference<Throwable> failure = new AtomicReference<>();
        BlockState[] states = {state(), state()};
        BlockPos[][][] seen = new BlockPos[16][16][16];
        List<Thread> threads = new ArrayList<>();
        for (int t = 0; t < 4; t++) {
            int seed = t;
            Thread thread = new Thread(() -> {
                Random random = new Random(seed);
                try {
                    for (int i = 0; i < 200_000; i++) {
                        int x = random.nextInt(16), y = 104 + random.nextInt(16), z = random.nextInt(16);
                        BlockPos pos = StructureTemplateBlocks.internPosition(new BlockPos(x, y, z));
                        if (pos.getX() != x || pos.getY() != y || pos.getZ() != z) {
                            throw new AssertionError("Got " + pos + " for " + x + " " + y + " " + z);
                        }
                        synchronized (seen) {
                            BlockPos before = seen[x][y - 104][z];
                            if (before == null) seen[x][y - 104][z] = pos;
                            else if (before != pos) throw new AssertionError("Two instances for " + pos);
                        }
                        BlockState state = states[random.nextInt(2)];
                        StructureBlockInfo info = StructureTemplateBlocks.internBlock(new StructureBlockInfo(pos, state, null));
                        if (info.state() != state || info.pos() != pos) {
                            throw new AssertionError("Got " + info + " for " + pos);
                        }
                    }
                } catch (Throwable e) {
                    failure.compareAndSet(null, e);
                }
            });
            threads.add(thread);
            thread.start();
        }
        for (Thread thread : threads) thread.join();
        assertNull(failure.get());
    }

    @Test
    public void concurrentUseReturnsEqualValues() throws InterruptedException {
        AtomicReference<Throwable> failure = new AtomicReference<>();
        BlockState[] states = {state(), state()};
        List<Thread> threads = new ArrayList<>();
        for (int t = 0; t < 4; t++) {
            int seed = t;
            Thread thread = new Thread(() -> {
                Random random = new Random(seed);
                try {
                    for (int i = 0; i < 200_000; i++) {
                        int x = random.nextInt(32), y = random.nextInt(32), z = random.nextInt(32);
                        BlockPos pos = StructureTemplateBlocks.sharePosition(new BlockPos(x, y, z));
                        if (pos.getX() != x || pos.getY() != y || pos.getZ() != z) {
                            throw new AssertionError("Got " + pos + " for " + x + " " + y + " " + z);
                        }
                        BlockState state = states[random.nextInt(2)];
                        StructureBlockInfo info = StructureTemplateBlocks.share(new StructureBlockInfo(pos, state, null));
                        if (info.state() != state || !info.pos().equals(pos)) {
                            throw new AssertionError("Got " + info + " for " + pos);
                        }
                    }
                } catch (Throwable e) {
                    failure.compareAndSet(null, e);
                }
            });
            threads.add(thread);
            thread.start();
        }
        for (Thread thread : threads) thread.join();
        assertNull(failure.get());
    }
}
