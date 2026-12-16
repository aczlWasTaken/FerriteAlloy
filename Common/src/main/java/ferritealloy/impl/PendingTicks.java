package ferritealloy.impl;

import net.minecraft.core.BlockPos;
import net.minecraft.world.ticks.SavedTick;
import net.minecraft.world.ticks.ScheduledTick;
import net.minecraft.world.ticks.TickPriority;

import java.util.AbstractList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.RandomAccess;
import java.util.Set;

public final class PendingTicks {
    static final int MIN_PACKED_SIZE = 2;
    static final int MAX_TYPES = 256;
    private static final TickPriority[] PRIORITIES = TickPriority.values();

    private PendingTicks() {}

    public static <T> List<SavedTick<T>> pack(List<SavedTick<T>> ticks) {
        if (ticks == null || ticks instanceof Packed<T> || ticks.size() < MIN_PACKED_SIZE) {
            return ticks;
        }
        int size = ticks.size();
        long[] positions = new long[size];
        int[] delays = new int[size];
        byte[] priorities = new byte[size];
        byte[] typeIndices = new byte[size];
        Map<Object, Integer> typeIndex = new IdentityHashMap<>();
        Object[] types = new Object[4];
        int i = 0;
        for (SavedTick<T> tick : ticks) {
            if (tick == null || i >= size) {
                return ticks;
            }
            BlockPos pos = tick.pos();
            long packed = pos.asLong();
            if (BlockPos.getX(packed) != pos.getX() || BlockPos.getY(packed) != pos.getY()
                    || BlockPos.getZ(packed) != pos.getZ()) {
                return ticks;
            }
            Integer index = typeIndex.get(tick.type());
            if (index == null) {
                if (typeIndex.size() == MAX_TYPES) {
                    return ticks;
                }
                index = typeIndex.size();
                typeIndex.put(tick.type(), index);
                if (index == types.length) {
                    types = Arrays.copyOf(types, types.length * 2);
                }
                types[index] = tick.type();
            }
            positions[i] = packed;
            delays[i] = tick.delay();
            priorities[i] = (byte) tick.priority().ordinal();
            typeIndices[i] = (byte) (int) index;
            i++;
        }
        if (i != size) {
            return ticks;
        }
        return new Packed<>(positions, delays, priorities, typeIndices, Arrays.copyOf(types, typeIndex.size()));
    }

    public static <T> void addProbes(Set<ScheduledTick<?>> ticksPerPosition, List<SavedTick<T>> pending) {
        if (pending == null) {
            return;
        }
        for (SavedTick<T> tick : pending) {
            ticksPerPosition.add(ScheduledTick.probe(tick.type(), tick.pos()));
        }
    }

    static final class Packed<T> extends AbstractList<SavedTick<T>> implements RandomAccess {
        private final long[] positions;
        private final int[] delays;
        private final byte[] priorities;
        private final byte[] typeIndices;
        private final Object[] types;

        private Packed(long[] positions, int[] delays, byte[] priorities, byte[] typeIndices, Object[] types) {
            this.positions = positions;
            this.delays = delays;
            this.priorities = priorities;
            this.typeIndices = typeIndices;
            this.types = types;
        }

        @Override
        @SuppressWarnings("unchecked")
        public SavedTick<T> get(int index) {
            return new SavedTick<>(
                    (T) types[typeIndices[index] & 0xFF],
                    BlockPos.of(positions[index]),
                    delays[index],
                    PRIORITIES[priorities[index]]
            );
        }

        @Override
        public int size() {
            return positions.length;
        }

        int typeCount() {
            return types.length;
        }
    }
}
