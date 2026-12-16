package ferritealloy.impl;

import com.google.common.collect.MapMaker;
import ferritealloy.ducks.BlockStateCacheFields;
import ferritealloy.util.Constants;
import net.minecraft.world.level.block.state.BlockBehaviour.BlockStateBase;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.concurrent.ConcurrentMap;

public final class BlockStateCacheSharing {
    private BlockStateCacheSharing() {}

    static final class Key {
        private final Object collisionShape;
        private final boolean largeCollisionShape;
        private final boolean fullBlock;
        private final boolean[] faceSturdy;
        private final int hash;

        Key(Object collisionShape, boolean largeCollisionShape, boolean fullBlock, boolean[] faceSturdy) {
            this.collisionShape = collisionShape;
            this.largeCollisionShape = largeCollisionShape;
            this.fullBlock = fullBlock;
            this.faceSturdy = faceSturdy;
            int h = System.identityHashCode(collisionShape);
            h = 31 * h + (largeCollisionShape ? 1 : 0);
            h = 31 * h + (fullBlock ? 1 : 0);
            this.hash = 31 * h + Arrays.hashCode(faceSturdy);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key other
                    && collisionShape == other.collisionShape
                    && largeCollisionShape == other.largeCollisionShape
                    && fullBlock == other.fullBlock
                    && Arrays.equals(faceSturdy, other.faceSturdy);
        }

        @Override
        public int hashCode() {
            return hash;
        }
    }

    public static final class Interner<V> {
        private final ConcurrentMap<Key, V> map = new MapMaker().weakValues().makeMap();

        public V intern(Object collisionShape, boolean large, boolean fullBlock, boolean[] faceSturdy, V candidate) {
            V existing = map.putIfAbsent(new Key(collisionShape, large, fullBlock, faceSturdy), candidate);
            return existing != null ? existing : candidate;
        }

        public int size() {
            return map.size();
        }
    }

    private static final Interner<Object> CACHES = new Interner<>();

    private static final class Accessors {
        static final MethodHandle SET;

        static {
            try {
                Field field = BlockStateBase.class.getDeclaredField(
                        Constants.PLATFORM_HOOKS.computeBlockstateCacheFieldName()
                );
                field.setAccessible(true);
                MethodHandles.Lookup lookup = MethodHandles.lookup();
                SET = lookup.unreflectSetter(field);
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
        }
    }

    static void shareCache(BlockStateBase state, BlockStateCacheFields cache) {
        Object canonical = CACHES.intern(
                cache.getCollisionShape(), cache.ferritealloy$largeCollisionShape(),
                cache.ferritealloy$isCollisionShapeFullBlock(), cache.getFaceSturdy(), cache
        );
        if (canonical == cache) return;
        try {
            Accessors.SET.invoke(state, canonical);
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }
}
