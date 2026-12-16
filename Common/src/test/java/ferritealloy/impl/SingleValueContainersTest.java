package ferritealloy.impl;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.CrudeIncrementalIntIdentityHashBiMap;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.Strategy;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class SingleValueContainersTest {
    private record Values(String a, String b, String c, Strategy<String> strategy) {}

    private static Values values() {
        var ids = CrudeIncrementalIntIdentityHashBiMap.<String>create(8);
        Values v = new Values(new String("a"), new String("b"), new String("c"), Strategy.createForBlockStates(ids));
        ids.add(v.a);
        ids.add(v.b);
        ids.add(v.c);
        return v;
    }

    private static PalettedContainer<String> shared(String value, Strategy<String> strategy) {
        var container = new PalettedContainer<>(value, strategy);
        SingleValueContainers.share(container);
        return container;
    }

    private static void assertAll(PalettedContainer<String> container, String expected) {
        container.getAll(value -> assertSame(expected, value));
    }

    @Test
    public void sharesContainersWithTheSameValueOnly() {
        Values v = values();
        var first = shared(v.a, v.strategy);
        var second = shared(v.a, v.strategy);
        var other = shared(v.b, v.strategy);
        assertTrue(SingleValueContainers.sameData(first, second));
        assertFalse(SingleValueContainers.sameData(first, other));
        assertAll(first, v.a);
        assertAll(second, v.a);
        assertAll(other, v.b);
        assertTrue(first.maybeHas(v.a::equals));
    }

    @Test
    public void writingAnotherValueLeavesTheOtherContainersAlone() {
        Values v = values();
        var first = shared(v.a, v.strategy);
        var second = shared(v.a, v.strategy);
        assertSame(v.a, first.getAndSet(1, 2, 3, v.b));
        assertSame(v.b, first.get(1, 2, 3));
        assertSame(v.a, first.get(0, 0, 0));
        assertFalse(SingleValueContainers.sameData(first, second));
        assertAll(second, v.a);
        second.set(4, 5, 6, v.a);
        assertTrue(SingleValueContainers.sameData(second, shared(v.a, v.strategy)));
        assertAll(second, v.a);
    }

    @Test
    public void readingIntoASharedContainerOnlyChangesThatContainer() {
        Values v = values();
        var target = shared(v.a, v.strategy);
        var bystander = shared(v.a, v.strategy);
        var source = shared(v.c, v.strategy);

        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        source.write(buf);
        SingleValueContainers.unshare(target);
        assertFalse(SingleValueContainers.sameData(target, bystander));
        target.read(buf);
        SingleValueContainers.share(target);
        assertAll(target, v.c);
        assertAll(bystander, v.a);
        assertTrue(SingleValueContainers.sameData(target, source));
    }

    @Test
    public void readingMixedContentsIntoASharedContainer() {
        Values v = values();
        var target = shared(v.a, v.strategy);
        var bystander = shared(v.a, v.strategy);
        var source = new PalettedContainer<>(v.b, v.strategy);
        source.set(0, 0, 0, v.c);

        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        source.write(buf);
        SingleValueContainers.unshare(target);
        target.read(buf);
        SingleValueContainers.share(target);
        assertSame(v.c, target.get(0, 0, 0));
        assertSame(v.b, target.get(15, 15, 15));
        assertAll(bystander, v.a);
    }

    @Test
    public void copiesAndRecreatedContainersShareToo() {
        Values v = values();
        var original = shared(v.b, v.strategy);
        var copy = original.copy();
        SingleValueContainers.share(copy);
        assertTrue(SingleValueContainers.sameData(original, copy));
        var recreated = original.recreate();
        SingleValueContainers.share(recreated);
        assertTrue(SingleValueContainers.sameData(original, recreated));
        copy.set(0, 0, 0, v.c);
        assertAll(original, v.b);
    }

    @Test
    public void leavesContainersWithSeveralValuesAlone() {
        Values v = values();
        var mixed = new PalettedContainer<>(v.a, v.strategy);
        mixed.set(0, 0, 0, v.b);
        var mixedTwin = new PalettedContainer<>(v.a, v.strategy);
        mixedTwin.set(0, 0, 0, v.b);
        SingleValueContainers.share(mixed);
        SingleValueContainers.share(mixedTwin);
        SingleValueContainers.unshare(mixed);
        assertFalse(SingleValueContainers.sameData(mixed, mixedTwin));
        assertSame(v.b, mixed.get(0, 0, 0));
        assertSame(v.a, mixed.get(1, 0, 0));
    }

    @Test
    public void unshareLeavesAContainerWithItsOwnDataAlone() {
        Values v = values();
        var first = shared(v.c, v.strategy);
        var own = new PalettedContainer<>(v.c, v.strategy);
        long before = SingleValueContainers.unshared();
        SingleValueContainers.unshare(own);
        assertEquals(before, SingleValueContainers.unshared());
        SingleValueContainers.share(own);
        assertTrue(SingleValueContainers.sameData(first, own));
    }

    @Test
    public void initializerBuiltContainersShareOnceFilled() {
        Values v = values();
        var uniform = PalettedContainer.fromInitializer(v.strategy, (x, y, z) -> v.a);
        SingleValueContainers.share(uniform);
        var plain = shared(v.a, v.strategy);
        assertTrue(SingleValueContainers.sameData(uniform, plain));
        assertAll(uniform, v.a);

        var mixed = PalettedContainer.fromInitializer(v.strategy, (x, y, z) -> x == 0 ? v.b : v.a);
        SingleValueContainers.share(mixed);
        assertFalse(SingleValueContainers.sameData(mixed, plain));
        assertSame(v.b, mixed.get(0, 0, 0));
        assertSame(v.a, mixed.get(1, 0, 0));

        uniform.set(1, 2, 3, v.c);
        assertSame(v.c, uniform.get(1, 2, 3));
        assertFalse(SingleValueContainers.sameData(uniform, plain));
        assertAll(plain, v.a);
    }

    @Test
    public void fromInitializerIsTheStaticFactoryTheMixinHooks() throws NoSuchMethodException {
        var method = PalettedContainer.class.getDeclaredMethod(
                "fromInitializer", Strategy.class, PalettedContainer.Initializer.class);
        assertTrue(java.lang.reflect.Modifier.isStatic(method.getModifiers()));
        assertEquals(PalettedContainer.class, method.getReturnType());
    }
}
