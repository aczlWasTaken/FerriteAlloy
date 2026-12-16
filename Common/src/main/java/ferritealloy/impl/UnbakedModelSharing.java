package ferritealloy.impl;

import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.SingleVariant;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.renderer.block.dispatch.WeightedVariants;
import net.minecraft.client.renderer.block.dispatch.multipart.MultiPartModel;
import net.minecraft.resources.Identifier;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.LongAdder;

public final class UnbakedModelSharing {
    private static final Logger LOGGER = LoggerFactory.getLogger("ferritealloy");
    private static final LongAdder ENTRIES = new LongAdder();
    private static final LongAdder ROOTS_REBUILT = new LongAdder();
    private static final LongAdder VARIANTS_SEEN = new LongAdder();
    private static final LongAdder IDS_SAVED = new LongAdder();
    private static final LongAdder STATES_SAVED = new LongAdder();
    private static final LongAdder VARIANTS_SAVED = new LongAdder();

    private static final MethodHandle SIMPLE_ROOT_CONTENTS;
    private static final MethodHandle MULTIPART_SELECTORS;

    static {
        MethodHandle contents = null;
        MethodHandle selectors = null;
        try {
            Class<?> simple = BlockStateModel.SimpleCachedUnbakedRoot.class;
            contents = MethodHandles.privateLookupIn(simple, MethodHandles.lookup())
                    .findGetter(simple, "contents", BlockStateModel.Unbaked.class);
            Class<?> multi = MultiPartModel.Unbaked.class;
            selectors = MethodHandles.privateLookupIn(multi, MethodHandles.lookup())
                    .findGetter(multi, "selectors", List.class);
        } catch (ReflectiveOperationException | RuntimeException e) {
            LOGGER.warn("Could not read vanilla's unbaked block state roots, model sharing is off", e);
        }
        SIMPLE_ROOT_CONTENTS = contents;
        MULTIPART_SELECTORS = selectors;
    }

    private final Map<Identifier, Identifier> ids = new HashMap<>();
    private final Map<Variant.SimpleModelState, Variant.SimpleModelState> states = new HashMap<>();
    private final Map<Variant, SingleVariant.Unbaked> units = new HashMap<>();
    private final Map<Variant, Variant> variants = new HashMap<>();
    private final IdentityHashMap<Object, Object> rebuilt = new IdentityHashMap<>();

    private UnbakedModelSharing() {
    }

    public static <K, U> int share(Map<K, U> roots) {
        if (SIMPLE_ROOT_CONTENTS == null || MULTIPART_SELECTORS == null) {
            return 0;
        }
        UnbakedModelSharing sharing = new UnbakedModelSharing();
        int changed = 0;
        for (Map.Entry<K, U> entry : roots.entrySet()) {
            ENTRIES.increment();
            U root = entry.getValue();
            Object shared = sharing.root(root);
            if (shared != root) {
                @SuppressWarnings("unchecked")
                U sharedRoot = (U) shared;
                entry.setValue(sharedRoot);
                changed++;
            }
        }
        return changed;
    }

    public static void shareQuietly(Map<?, ?> roots) {
        try {
            int changed = share(roots);
            LOGGER.info("Shared parts of {} of {} unbaked block state roots", changed, roots.size());
        } catch (RuntimeException e) {
            LOGGER.warn("Could not share the unbaked block state models, keeping the rest as loaded", e);
        }
    }

    private Object root(Object root) {
        if (root == null) {
            return null;
        }
        Object known = rebuilt.get(root);
        if (known != null) {
            return known;
        }
        Object result = root;
        Class<?> type = root.getClass();
        if (type == BlockStateModel.SimpleCachedUnbakedRoot.class) {
            BlockStateModel.Unbaked contents = (BlockStateModel.Unbaked) invoke(SIMPLE_ROOT_CONTENTS, root);
            BlockStateModel.Unbaked shared = unbaked(contents);
            if (shared != contents) {
                result = new BlockStateModel.SimpleCachedUnbakedRoot(shared);
            }
        } else if (type == MultiPartModel.Unbaked.class) {
            @SuppressWarnings("unchecked")
            List<MultiPartModel.Selector<BlockStateModel.Unbaked>> selectors =
                    (List<MultiPartModel.Selector<BlockStateModel.Unbaked>>) invoke(MULTIPART_SELECTORS, root);
            List<MultiPartModel.Selector<BlockStateModel.Unbaked>> sharedSelectors = new ArrayList<>(selectors.size());
            boolean changed = false;
            for (MultiPartModel.Selector<BlockStateModel.Unbaked> selector : selectors) {
                BlockStateModel.Unbaked model = selector.model();
                BlockStateModel.Unbaked shared = unbaked(model);
                if (shared != model) {
                    changed = true;
                    sharedSelectors.add(new MultiPartModel.Selector<>(selector.condition(), shared));
                } else {
                    sharedSelectors.add(selector);
                }
            }
            if (changed) {
                result = new MultiPartModel.Unbaked(List.copyOf(sharedSelectors));
            }
        }
        if (result != root) {
            ROOTS_REBUILT.increment();
        }
        rebuilt.put(root, result);
        return result;
    }

    private BlockStateModel.Unbaked unbaked(BlockStateModel.Unbaked model) {
        if (model == null) {
            return null;
        }
        Class<?> type = model.getClass();
        if (type == SingleVariant.Unbaked.class) {
            Variant variant = ((SingleVariant.Unbaked) model).variant();
            VARIANTS_SEEN.increment();
            Variant canonical = variant(variant);
            SingleVariant.Unbaked unit = units.get(canonical);
            if (unit == null) {
                unit = canonical == variant ? (SingleVariant.Unbaked) model : new SingleVariant.Unbaked(canonical);
                units.put(canonical, unit);
            }
            return unit;
        }
        if (type == WeightedVariants.Unbaked.class) {
            List<Weighted<BlockStateModel.Unbaked>> entries = ((WeightedVariants.Unbaked) model).entries().unwrap();
            List<Weighted<BlockStateModel.Unbaked>> shared = new ArrayList<>(entries.size());
            boolean changed = false;
            for (Weighted<BlockStateModel.Unbaked> entry : entries) {
                BlockStateModel.Unbaked value = unbaked(entry.value());
                if (value != entry.value()) {
                    changed = true;
                    shared.add(new Weighted<>(value, entry.weight()));
                } else {
                    shared.add(entry);
                }
            }
            return changed ? new WeightedVariants.Unbaked(WeightedList.of(shared)) : model;
        }
        return model;
    }

    private Variant variant(Variant variant) {
        Identifier id = variant.modelLocation();
        Identifier sharedId = ids.putIfAbsent(id, id);
        if (sharedId == null) {
            sharedId = id;
        } else if (sharedId != id) {
            IDS_SAVED.increment();
        }
        Variant.SimpleModelState state = variant.modelState();
        Variant.SimpleModelState sharedState = states.putIfAbsent(state, state);
        if (sharedState == null) {
            sharedState = state;
        } else if (sharedState != state) {
            STATES_SAVED.increment();
        }
        Variant candidate = sharedId == id && sharedState == state ? variant : new Variant(sharedId, sharedState);
        Variant canonical = variants.putIfAbsent(candidate, candidate);
        if (canonical == null) {
            return candidate;
        }
        if (canonical != variant) {
            VARIANTS_SAVED.increment();
        }
        return canonical;
    }

    private static Object invoke(MethodHandle getter, Object target) {
        try {
            return getter.invoke(target);
        } catch (Throwable t) {
            throw new IllegalStateException("Could not read an unbaked block state root", t);
        }
    }

    public static long entries() {
        return ENTRIES.sum();
    }

    public static long rootsRebuilt() {
        return ROOTS_REBUILT.sum();
    }

    public static long variantsSeen() {
        return VARIANTS_SEEN.sum();
    }

    public static long idsShared() {
        return IDS_SAVED.sum();
    }

    public static long rotationsShared() {
        return STATES_SAVED.sum();
    }

    public static long variantsShared() {
        return VARIANTS_SAVED.sum();
    }
}
