package ferritealloy.impl;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.CrudeIncrementalIntIdentityHashBiMap;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.Strategy;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

public class SingleplayerChunkSharingTest {
    private static final int VALUES = 40;

    private record Values(List<String> v, Strategy<String> strategy) {
        String get(int i) {
            return v.get(i);
        }
    }

    private static Values values() {
        var ids = CrudeIncrementalIntIdentityHashBiMap.<String>create(64);
        List<String> list = new ArrayList<>();
        for (int i = 0; i < VALUES; i++) {
            String s = new String("v" + i);
            list.add(s);
            ids.add(s);
        }
        return new Values(list, Strategy.createForBlockStates(ids));
    }

    private static PalettedContainer<String> server(Values v, int distinct) {
        var container = new PalettedContainer<>(v.get(0), v.strategy);
        for (int i = 0; i < 4096; i++) {
            if (i % 7 == 0 || i % 11 == 0) {
                container.set(i & 15, (i >> 8) & 15, (i >> 4) & 15, v.get(i % distinct));
            }
        }
        return container;
    }

    private static PalettedContainer<String> clientCopyOf(PalettedContainer<String> server, Values v) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        server.write(buf);
        var client = new PalettedContainer<>(v.get(0), v.strategy);
        SingleplayerChunkSharing.beforeWrite(client);
        client.read(buf);
        return client;
    }

    private static List<String> contents(PalettedContainer<String> container) {
        List<String> out = new ArrayList<>(4096);
        for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
            out.add(container.get(x, y, z));
        }
        return out;
    }

    private static void assertSameContents(List<String> expected, PalettedContainer<String> actual) {
        List<String> got = contents(actual);
        for (int i = 0; i < expected.size(); i++) {
            assertSame(expected.get(i), got.get(i), "entry " + i);
        }
    }

    private static Object share(PalettedContainer<String> server, PalettedContainer<String> client) {
        Object frozen = SingleplayerChunkSharing.freezeIfShareable(server);
        assertNotNull(frozen);
        SingleplayerChunkSharing.adoptInto(client, frozen);
        return frozen;
    }

    @Test
    public void equalContainersShareTheServersData() {
        for (int distinct : new int[]{2, 5, 16, 30}) {
            Values v = values();
            var server = server(v, distinct);
            var client = clientCopyOf(server, v);
            List<String> expected = contents(server);
            assertFalse(SingleplayerChunkSharing.sameData(server, client));
            share(server, client);
            assertTrue(SingleplayerChunkSharing.sameData(server, client), "distinct=" + distinct);
            assertTrue(SingleplayerChunkSharing.holdsFrozenData(client));
            assertSameContents(expected, client);
            assertSameContents(expected, server);
        }
    }

    @Test
    public void serverWritesDoNotReachTheClient() {
        Values v = values();
        var server = server(v, 5);
        var client = clientCopyOf(server, v);
        share(server, client);
        List<String> before = contents(client);

        SingleplayerChunkSharing.beforeWrite(server);
        server.set(1, 2, 3, v.get(4));
        SingleplayerChunkSharing.beforeWrite(server);
        server.getAndSet(4, 5, 6, v.get(20));

        assertFalse(SingleplayerChunkSharing.sameData(server, client));
        assertFalse(SingleplayerChunkSharing.holdsFrozenData(server));
        assertSameContents(before, client);
        assertSame(v.get(4), server.get(1, 2, 3));
        assertSame(v.get(20), server.get(4, 5, 6));
        assertSame(before.get(0), server.get(0, 0, 0));
    }

    @Test
    public void writingTheValueAlreadyThereKeepsSharing() {
        Values v = values();
        var server = server(v, 5);
        var client = clientCopyOf(server, v);
        share(server, client);
        String current = server.get(7, 0, 0);
        int index = 7;

        assertTrue(SingleplayerChunkSharing.skipUnchangedWrite(server, index, current));
        assertTrue(SingleplayerChunkSharing.sameData(server, client));
        String other = current == v.get(1) ? v.get(2) : v.get(1);
        assertFalse(SingleplayerChunkSharing.skipUnchangedWrite(server, index, other));
        assertFalse(SingleplayerChunkSharing.sameData(server, client));
        assertSame(current, server.getAndSet(7, 0, 0, other));
        assertSame(current, client.get(7, 0, 0));
        assertFalse(SingleplayerChunkSharing.skipUnchangedWrite(server, index, other));
    }

    @Test
    public void clientWritesDoNotReachTheServer() {
        Values v = values();
        var server = server(v, 16);
        var client = clientCopyOf(server, v);
        share(server, client);
        List<String> before = contents(server);

        SingleplayerChunkSharing.beforeWrite(client);
        client.getAndSetUnchecked(15, 15, 15, v.get(39));
        assertSame(v.get(39), client.get(15, 15, 15));
        assertSameContents(before, server);
        assertTrue(SingleplayerChunkSharing.holdsFrozenData(server));
    }

    @Test
    public void readingIntoASharedContainerOnlyChangesThatContainer() {
        Values v = values();
        var server = server(v, 5);
        var client = clientCopyOf(server, v);
        share(server, client);
        List<String> before = contents(server);

        var other = server(v, 3);
        other.set(0, 0, 0, v.get(2));
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        other.write(buf);
        SingleplayerChunkSharing.beforeWrite(client);
        client.read(buf);

        assertSameContents(contents(other), client);
        assertSameContents(before, server);
    }

    @Test
    public void differentContentsAreNotShared() {
        Values v = values();
        var server = server(v, 5);
        var client = clientCopyOf(server, v);
        SingleplayerChunkSharing.beforeWrite(client);
        client.set(3, 3, 3, v.get(1));
        long rejected = SingleplayerChunkSharing.rejected();
        share(server, client);
        assertFalse(SingleplayerChunkSharing.sameData(server, client));
        assertEquals(rejected + 1, SingleplayerChunkSharing.rejected());
        assertSame(v.get(1), client.get(3, 3, 3));

        var reordered = new PalettedContainer<>(v.get(1), v.strategy);
        var original = new PalettedContainer<>(v.get(0), v.strategy);
        SingleplayerChunkSharing.beforeWrite(reordered);
        reordered.set(0, 0, 0, v.get(0));
        SingleplayerChunkSharing.beforeWrite(original);
        original.set(0, 0, 0, v.get(1));
        share(original, reordered);
        assertFalse(SingleplayerChunkSharing.sameData(original, reordered));
        assertSame(v.get(0), reordered.get(0, 0, 0));
        assertSame(v.get(1), reordered.get(1, 0, 0));
    }

    @Test
    public void singleValueContainersAreNotFrozen() {
        Values v = values();
        var uniform = new PalettedContainer<>(v.get(3), v.strategy);
        assertNull(SingleplayerChunkSharing.freezeIfShareable(uniform));
        assertFalse(SingleplayerChunkSharing.holdsFrozenData(uniform));
    }

    @Test
    public void copiesOfASharedContainerAreIndependent() {
        Values v = values();
        var server = server(v, 5);
        var client = clientCopyOf(server, v);
        share(server, client);
        List<String> before = contents(server);

        var copy = client.copy();
        assertFalse(SingleplayerChunkSharing.holdsFrozenData(copy));
        SingleplayerChunkSharing.beforeWrite(copy);
        copy.set(0, 0, 0, v.get(30));
        assertSameContents(before, server);
        assertSameContents(before, client);
        assertTrue(SingleplayerChunkSharing.sameData(server, client));
    }

    @Test
    public void frozenDataNeverChangesWhileBothSidesWriteConcurrently() throws Exception {
        Values v = values();
        var server = server(v, 16);
        var client = clientCopyOf(server, v);
        share(server, client);
        List<String> frozenContents = contents(server);
        var witness = clientCopyOf(server, v);
        SingleplayerChunkSharing.adoptInto(witness, SingleplayerChunkSharing.freezeIfShareable(server));
        assertTrue(SingleplayerChunkSharing.sameData(server, witness));

        CountDownLatch start = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        List<Thread> threads = new ArrayList<>();
        for (PalettedContainer<String> side : List.of(server, client)) {
            Thread t = new Thread(() -> {
                try {
                    start.await();
                    for (int i = 0; i < 20_000; i++) {
                        SingleplayerChunkSharing.beforeWrite(side);
                        side.getAndSetUnchecked(i & 15, (i >> 4) & 15, (i >> 8) & 15, v.get(i % VALUES));
                    }
                } catch (Throwable e) {
                    failure.compareAndSet(null, e);
                }
            });
            threads.add(t);
            t.start();
        }
        start.countDown();
        for (Thread t : threads) t.join();
        if (failure.get() != null) fail(failure.get());
        assertSameContents(frozenContents, witness);
    }
}
