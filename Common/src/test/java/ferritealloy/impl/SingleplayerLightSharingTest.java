package ferritealloy.impl;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.lighting.BlockLightSectionStorage;
import net.minecraft.world.level.lighting.DataLayerStorageMap;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

public class SingleplayerLightSharingTest {
    private static final ResourceKey<Level> DIM = ResourceKey.create(Registries.DIMENSION, Identifier.withDefaultNamespace("light_test"));
    private static final int MIN = -5;

    @BeforeAll
    public static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static byte[] noise(long seed) {
        byte[] data = new byte[2048];
        new Random(seed).nextBytes(data);
        return data;
    }

    private static DataLayer offerBlockLight(int chunkX, int sectionY, int chunkZ, long seed) {
        DataLayer server = new DataLayer(noise(seed));
        SingleplayerLightSharing.markShared(server);
        DataLayer[] block = new DataLayer[24];
        block[sectionY - MIN] = server;
        SingleplayerLightSharing.putOffer(DIM, new ChunkPos(chunkX, chunkZ), MIN, null, block);
        return server;
    }

    private static DataLayerStorageMap<?> map(long key, DataLayer layer) {
        var backing = new Long2ObjectOpenHashMap<DataLayer>();
        backing.put(key, layer);
        try {
            Class<?> type = Class.forName(BlockLightSectionStorage.class.getName() + "$BlockDataLayerStorageMap");
            Constructor<?> constructor = type.getDeclaredConstructor(Long2ObjectOpenHashMap.class);
            constructor.setAccessible(true);
            return (DataLayerStorageMap<?>) constructor.newInstance(backing);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    public void adoptsTheServersLayerWhenTheBytesAreEqual() {
        DataLayer server = offerBlockLight(3, 2, -7, 1);
        DataLayer received = new DataLayer(server.getData().clone());
        SectionPos pos = SectionPos.of(3, 2, -7);
        assertSame(server, SingleplayerLightSharing.adopt(DIM, LightLayer.BLOCK, pos, received));
        assertSame(received, SingleplayerLightSharing.adopt(DIM, LightLayer.SKY, pos, received));
        assertSame(received, SingleplayerLightSharing.adopt(DIM, LightLayer.BLOCK, SectionPos.of(3, 3, -7), received));
        assertSame(received, SingleplayerLightSharing.adopt(DIM, LightLayer.BLOCK, SectionPos.of(4, 2, -7), received));
        assertSame(received, SingleplayerLightSharing.adopt(Level.NETHER, LightLayer.BLOCK, pos, received));
    }

    @Test
    public void keepsItsOwnLayerWhenTheBytesDifferOrItIsUniform() {
        DataLayer server = offerBlockLight(1, 0, 1, 2);
        SectionPos pos = SectionPos.of(1, 0, 1);
        byte[] different = server.getData().clone();
        different[1234] ^= 0x10;
        DataLayer received = new DataLayer(different);
        long rejected = SingleplayerLightSharing.rejected();
        assertSame(received, SingleplayerLightSharing.adopt(DIM, LightLayer.BLOCK, pos, received));
        assertEquals(rejected + 1, SingleplayerLightSharing.rejected());
        DataLayer uniform = new DataLayer(15);
        assertSame(uniform, SingleplayerLightSharing.adopt(DIM, LightLayer.BLOCK, pos, uniform));
        assertNull(SingleplayerLightSharing.adopt(DIM, LightLayer.BLOCK, pos, null));
    }

    @Test
    public void finishingTheChunkDropsItsOffer() {
        DataLayer server = offerBlockLight(9, 1, 9, 3);
        SingleplayerLightSharing.finishChunk(DIM, 9, 9);
        DataLayer received = new DataLayer(server.getData().clone());
        assertSame(received, SingleplayerLightSharing.adopt(DIM, LightLayer.BLOCK, SectionPos.of(9, 1, 9), received));
    }

    @Test
    public void leavingADimensionOnlyDropsItsOwnOffers() {
        SingleplayerLightSharing.clear();
        offerBlockLight(1, 1, 1, 6);
        offerBlockLight(2, 1, 2, 7);
        ResourceKey<Level> other = ResourceKey.create(Registries.DIMENSION, Identifier.withDefaultNamespace("light_test_2"));
        SingleplayerLightSharing.putOffer(other, new ChunkPos(1, 1), MIN, null, new DataLayer[24]);
        SingleplayerLightSharing.dropDimension(DIM);
        assertEquals(1, SingleplayerLightSharing.pendingOffers());
        SingleplayerLightSharing.dropDimension(other);
        assertEquals(0, SingleplayerLightSharing.pendingOffers());
    }

    @Test
    public void aSharedLayerMarkedChangedIsCopiedBeforeTheWrite() {
        DataLayer server = offerBlockLight(5, 4, 5, 4);
        byte[] before = server.getData().clone();
        DataLayer adopted = SingleplayerLightSharing.adopt(DIM, LightLayer.BLOCK, SectionPos.of(5, 4, 5),
                new DataLayer(before.clone()));
        assertSame(server, adopted);

        long key = SectionPos.asLong(5, 4, 5);
        var updating = map(key, adopted);
        LongSet changed = new LongOpenHashSet(new long[]{key});
        long copied = SingleplayerLightSharing.copiedOnWrite();
        SingleplayerLightSharing.beforeWrite(updating, changed, key);
        DataLayer own = updating.getLayer(key);
        assertNotSame(server, own);
        assertEquals(copied + 1, SingleplayerLightSharing.copiedOnWrite());
        assertFalse(SingleplayerLightSharing.isShared(own));

        own.set(1, 2, 3, (server.get(1, 2, 3) + 1) & 15);
        assertArrayEquals(before, server.getData(), "the server's layer must not change");
        SingleplayerLightSharing.beforeWrite(updating, changed, key);
        assertSame(own, updating.getLayer(key));
    }

    @Test
    public void leavesLayersVanillaCopiesItselfOrThatAreNotShared() {
        DataLayer server = offerBlockLight(6, 3, 6, 5);
        assertSame(server, SingleplayerLightSharing.adopt(DIM, LightLayer.BLOCK, SectionPos.of(6, 3, 6),
                new DataLayer(server.getData().clone())));
        long key = SectionPos.asLong(6, 3, 6);

        var updating = map(key, server);
        SingleplayerLightSharing.beforeWrite(updating, new LongOpenHashSet(), key);
        assertSame(server, updating.getLayer(key));

        DataLayer own = new DataLayer(noise(6));
        var privateMap = map(key, own);
        SingleplayerLightSharing.beforeWrite(privateMap, new LongOpenHashSet(new long[]{key}), key);
        assertSame(own, privateMap.getLayer(key));

        assertFalse(SingleplayerLightSharing.isShared(server.copy()));
    }
}
