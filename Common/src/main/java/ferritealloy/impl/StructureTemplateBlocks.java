package ferritealloy.impl;

import it.unimi.dsi.fastutil.HashCommon;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;

import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.concurrent.atomic.LongAdder;

public final class StructureTemplateBlocks {
    private static final int SIZE = 1 << 15;
    private static final AtomicReferenceArray<BlockPos> POSITIONS = new AtomicReferenceArray<>(SIZE);
    private static final AtomicReferenceArray<StructureBlockInfo> BLOCKS = new AtomicReferenceArray<>(SIZE);
    private static final LongAdder POSITION_HITS = new LongAdder();
    private static final LongAdder BLOCK_HITS = new LongAdder();
    private static final LongAdder LOOKUPS = new LongAdder();

    private StructureTemplateBlocks() {}

    private static int slot(BlockPos pos, int salt) {
        return HashCommon.mix(31 * (31 * (31 * pos.getX() + pos.getY()) + pos.getZ()) + salt) & (SIZE - 1);
    }

    public static BlockPos sharePosition(BlockPos pos) {
        if (pos.getClass() != BlockPos.class) return pos;
        int slot = slot(pos, 0);
        BlockPos existing = POSITIONS.get(slot);
        if (existing != null && existing.equals(pos)) {
            POSITION_HITS.increment();
            return existing;
        }
        POSITIONS.lazySet(slot, pos);
        return pos;
    }

    public static StructureBlockInfo share(StructureBlockInfo info) {
        LOOKUPS.increment();
        if (info.nbt() != null || info.pos().getClass() != BlockPos.class) return info;
        return shareBlock(info);
    }

    private static StructureBlockInfo shareBlock(StructureBlockInfo info) {
        int slot = slot(info.pos(), System.identityHashCode(info.state()));
        StructureBlockInfo existing = BLOCKS.get(slot);
        if (existing != null && existing.state() == info.state() && existing.pos().equals(info.pos())) {
            BLOCK_HITS.increment();
            return existing;
        }
        BLOCKS.lazySet(slot, info);
        return info;
    }

    private static final int EXACT_BITS = 7;
    private static final int PAGE_BITS = 3;
    private static final int DIR_BITS = EXACT_BITS - PAGE_BITS;
    private static final AtomicReferenceArray<AtomicReferenceArray<Object>> PAGES =
            new AtomicReferenceArray<>(1 << (3 * DIR_BITS));

    private static boolean inExactRange(BlockPos pos) {
        return ((pos.getX() | pos.getY() | pos.getZ()) >>> EXACT_BITS) == 0;
    }

    private static AtomicReferenceArray<Object> page(BlockPos pos) {
        int index = (((pos.getX() >> PAGE_BITS) << DIR_BITS | pos.getY() >> PAGE_BITS) << DIR_BITS) | pos.getZ() >> PAGE_BITS;
        AtomicReferenceArray<Object> page = PAGES.get(index);
        if (page == null) {
            AtomicReferenceArray<Object> created = new AtomicReferenceArray<>(1 << (3 * PAGE_BITS));
            page = PAGES.compareAndExchange(index, null, created);
            if (page == null) page = created;
        }
        return page;
    }

    private static int slotInPage(BlockPos pos) {
        int mask = (1 << PAGE_BITS) - 1;
        return (((pos.getX() & mask) << PAGE_BITS | pos.getY() & mask) << PAGE_BITS) | pos.getZ() & mask;
    }

    private static BlockPos posOf(Object slot) {
        return slot instanceof StructureBlockInfo info ? info.pos() : (BlockPos) slot;
    }

    public static BlockPos internPosition(BlockPos pos) {
        if (pos.getClass() != BlockPos.class || !inExactRange(pos)) return sharePosition(pos);
        AtomicReferenceArray<Object> page = page(pos);
        int slot = slotInPage(pos);
        Object current = page.get(slot);
        if (current == null) {
            current = page.compareAndExchange(slot, null, pos);
            if (current == null) return pos;
        }
        POSITION_HITS.increment();
        return posOf(current);
    }

    public static StructureBlockInfo internBlock(StructureBlockInfo info) {
        BlockPos pos = info.pos();
        if (info.nbt() != null || pos.getClass() != BlockPos.class || !inExactRange(pos)) return share(info);
        LOOKUPS.increment();
        AtomicReferenceArray<Object> page = page(pos);
        int slot = slotInPage(pos);
        Object current = page.get(slot);
        if (current instanceof StructureBlockInfo kept && kept.state() == info.state() && kept.pos() == pos) {
            BLOCK_HITS.increment();
            return kept;
        }
        StructureBlockInfo result = shareBlock(info);
        if (result == info && current != null && posOf(current) == pos) page.compareAndSet(slot, current, info);
        return result;
    }

    public static long lookups() {
        return LOOKUPS.sum();
    }

    public static long blockHits() {
        return BLOCK_HITS.sum();
    }

    public static long positionHits() {
        return POSITION_HITS.sum();
    }
}
