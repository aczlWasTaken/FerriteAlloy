package ferritealloy.impl;

import com.mojang.math.Quadrant;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.SingleVariant;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.renderer.block.dispatch.WeightedVariants;
import net.minecraft.client.renderer.block.dispatch.multipart.MultiPartModel;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.resources.Identifier;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class UnbakedModelSharingTest {
    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("mod", path);
    }

    private static Variant.SimpleModelState rotation(Quadrant y) {
        return new Variant.SimpleModelState(Quadrant.R0, y, Quadrant.R0, false);
    }

    private static Variant variant(String path, Quadrant y) {
        return new Variant(id(path), rotation(y));
    }

    private static BlockStateModel.SimpleCachedUnbakedRoot simpleRoot(String path, Quadrant y) {
        return new BlockStateModel.SimpleCachedUnbakedRoot(new SingleVariant.Unbaked(variant(path, y)));
    }

    private static Object contents(BlockStateModel.SimpleCachedUnbakedRoot root) throws ReflectiveOperationException {
        Field f = BlockStateModel.SimpleCachedUnbakedRoot.class.getDeclaredField("contents");
        f.setAccessible(true);
        return f.get(root);
    }

    private static Variant variantOf(Object root) throws ReflectiveOperationException {
        return ((SingleVariant.Unbaked) contents((BlockStateModel.SimpleCachedUnbakedRoot) root)).variant();
    }

    @Test
    void equalIdsRotationsAndVariantsAreSharedButRootsStaySeparate() throws Exception {
        Map<String, Object> roots = new LinkedHashMap<>();
        BlockStateModel.SimpleCachedUnbakedRoot a = simpleRoot("block/a", Quadrant.R0);
        BlockStateModel.SimpleCachedUnbakedRoot a2 = simpleRoot("block/a", Quadrant.R0);
        BlockStateModel.SimpleCachedUnbakedRoot aTurned = simpleRoot("block/a", Quadrant.R90);
        BlockStateModel.SimpleCachedUnbakedRoot b = simpleRoot("block/b", Quadrant.R90);
        roots.put("a", a);
        roots.put("a-copy", a2);
        roots.put("a-same-root", a);
        roots.put("a-turned", aTurned);
        roots.put("b", b);

        int rebuilt = UnbakedModelSharing.share(roots);

        assertEquals(3, rebuilt, "the copy, the turned one and b have parts to share; a is canonical");
        assertSame(a, roots.get("a"), "the first root of its kind is already canonical");
        assertNotSame(a2, roots.get("a-copy"));
        assertSame(variantOf(roots.get("a")), variantOf(roots.get("a-copy")), "equal variants share one instance");
        assertNotSame(roots.get("a"), roots.get("a-copy"), "equal roots must not be merged");
        assertSame(roots.get("a"), roots.get("a-same-root"), "states that shared a root still share it");
        assertSame(variantOf(roots.get("a")).modelLocation(), variantOf(roots.get("a-turned")).modelLocation(),
                "the same id under a different rotation is shared");
        assertSame(variantOf(roots.get("a-turned")).modelState(), variantOf(roots.get("b")).modelState(),
                "equal rotations are shared across models");
        assertEquals(variant("block/a", Quadrant.R0), variantOf(roots.get("a-copy")));
    }

    @Test
    void sharedRootsAreRebuiltOnceAndKeepTheirSharing() throws Exception {
        Map<String, Object> roots = new IdentityHashMap<>();
        BlockStateModel.SimpleCachedUnbakedRoot first = simpleRoot("block/a", Quadrant.R0);
        BlockStateModel.SimpleCachedUnbakedRoot second = simpleRoot("block/a", Quadrant.R0);
        String s1 = new String("s1");
        String s2 = new String("s2");
        String s3 = new String("s3");
        String s4 = new String("s4");
        roots.put(s1, first);
        roots.put(s2, second);
        roots.put(s3, second);
        roots.put(s4, second);

        UnbakedModelSharing.share(roots);

        assertSame(roots.get(s2), roots.get(s3), "the three states of the second root still share one root");
        assertSame(roots.get(s2), roots.get(s4));
        assertNotSame(roots.get(s1), roots.get(s2), "equal roots are not merged");
        boolean firstReplaced = roots.get(s1) != first;
        boolean secondReplaced = roots.get(s2) != second;
        assertTrue(firstReplaced ^ secondReplaced, "exactly one of the two equal roots is rebuilt");
    }

    @Test
    void weightedVariantsAndMultipartSelectorsAreSharedToo() throws Exception {
        BlockStateModel.Unbaked single = new SingleVariant.Unbaked(variant("block/a", Quadrant.R0));
        BlockStateModel.Unbaked weighted = new WeightedVariants.Unbaked(WeightedList.of(List.of(
                new Weighted<>(new SingleVariant.Unbaked(variant("block/a", Quadrant.R0)), 3),
                new Weighted<>(new SingleVariant.Unbaked(variant("block/b", Quadrant.R0)), 1))));
        MultiPartModel.Unbaked multipart = new MultiPartModel.Unbaked(List.of(
                new MultiPartModel.Selector<BlockStateModel.Unbaked>(s -> true, single),
                new MultiPartModel.Selector<BlockStateModel.Unbaked>(s -> false,
                        new SingleVariant.Unbaked(variant("block/a", Quadrant.R0)))));
        Map<String, Object> roots = new LinkedHashMap<>();
        roots.put("single", new BlockStateModel.SimpleCachedUnbakedRoot(single));
        roots.put("weighted", new BlockStateModel.SimpleCachedUnbakedRoot(weighted));
        roots.put("multipart", multipart);

        UnbakedModelSharing.share(roots);

        Variant canonical = variantOf(roots.get("single"));
        WeightedVariants.Unbaked sharedWeighted = (WeightedVariants.Unbaked)
                contents((BlockStateModel.SimpleCachedUnbakedRoot) roots.get("weighted"));
        List<Weighted<BlockStateModel.Unbaked>> entries = sharedWeighted.entries().unwrap();
        assertSame(canonical, ((SingleVariant.Unbaked) entries.get(0).value()).variant());
        assertEquals(3, entries.get(0).weight());
        assertEquals(1, entries.get(1).weight());
        assertSame(canonical.modelLocation(), ((SingleVariant.Unbaked) entries.get(0).value()).variant().modelLocation());

        MultiPartModel.Unbaked sharedMultipart = (MultiPartModel.Unbaked) roots.get("multipart");
        Field selectors = MultiPartModel.Unbaked.class.getDeclaredField("selectors");
        selectors.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<MultiPartModel.Selector<BlockStateModel.Unbaked>> list =
                (List<MultiPartModel.Selector<BlockStateModel.Unbaked>>) selectors.get(sharedMultipart);
        assertEquals(2, list.size());
        assertSame(single, list.get(0).model());
        assertSame(single, list.get(1).model(), "equal single variants are one object");
        assertTrue(list.get(0).condition().test(null));
        assertFalse(list.get(1).condition().test(null), "the conditions are carried over");
    }

    @Test
    void unknownRootsAndSubclassesAreLeftAlone() {
        BlockStateModel.UnbakedRoot custom = new BlockStateModel.UnbakedRoot() {
            @Override
            public BlockStateModel bake(BlockState state, ModelBaker baker) {
                return null;
            }

            @Override
            public Object visualEqualityGroup(BlockState state) {
                return this;
            }

            @Override
            public void resolveDependencies(ResolvableModel.Resolver resolver) {
            }
        };
        BlockStateModel.SimpleCachedUnbakedRoot subclass = new BlockStateModel.SimpleCachedUnbakedRoot(
                new SingleVariant.Unbaked(variant("block/a", Quadrant.R0))) {
        };
        BlockStateModel.SimpleCachedUnbakedRoot plain = simpleRoot("block/a", Quadrant.R0);
        Map<String, Object> roots = new LinkedHashMap<>();
        roots.put("plain", plain);
        roots.put("custom", custom);
        roots.put("subclass", subclass);
        roots.put("null", null);

        assertDoesNotThrow(() -> UnbakedModelSharing.share(roots));

        assertSame(custom, roots.get("custom"));
        assertSame(subclass, roots.get("subclass"));
        assertSame(plain, roots.get("plain"));
        assertNull(roots.get("null"));
    }

    @Test
    void anUnmodifiableMapIsReportedNotHalfChanged() {
        Map<String, Object> roots = Map.of("a", simpleRoot("block/a", Quadrant.R0), "b", simpleRoot("block/a", Quadrant.R0));
        assertThrows(UnsupportedOperationException.class, () -> UnbakedModelSharing.share(roots));
        assertDoesNotThrow(() -> UnbakedModelSharing.shareQuietly(roots));
    }
}
