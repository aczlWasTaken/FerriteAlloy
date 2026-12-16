package ferritealloy.impl;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.Interner;
import com.google.common.collect.Interners;
import net.minecraft.advancements.AdvancementRequirements;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.LongAdder;

public final class SharedStrings {
    private static final Interner<String> STRINGS = Interners.newWeakInterner();
    private static final String MINECRAFT = "minecraft";
    private static final LongAdder SHARED = new LongAdder();

    static {
        STRINGS.intern(MINECRAFT);
    }

    private SharedStrings() {}

    public static @Nullable String intern(@Nullable String text) {
        if (text == null) return null;
        String shared = STRINGS.intern(text);
        if (shared != text) SHARED.increment();
        return shared;
    }

    public static String namespace(String namespace) {
        if (namespace == MINECRAFT) return namespace;
        if (namespace.equals(MINECRAFT)) {
            SHARED.increment();
            return MINECRAFT;
        }
        return intern(namespace);
    }

    public static @Nullable String localeCode(@Nullable String code) {
        return code == null || code.isEmpty() ? code : intern(code);
    }

    public static AdvancementRequirements requirements(AdvancementRequirements requirements) {
        List<List<String>> lists = requirements.requirements();
        List<List<String>> shared = null;
        for (int i = 0; i < lists.size(); i++) {
            List<String> list = lists.get(i);
            List<String> sharedList = internAll(list);
            if (sharedList != list) {
                if (shared == null) shared = new ArrayList<>(lists);
                shared.set(i, sharedList);
            }
        }
        if (shared == null) return requirements;
        return new AdvancementRequirements(lists instanceof ImmutableList<?>
                ? ImmutableList.copyOf(shared)
                : List.copyOf(shared));
    }

    static List<String> internAll(List<String> list) {
        String[] shared = null;
        for (int i = 0; i < list.size(); i++) {
            String text = list.get(i);
            String canonical = intern(text);
            if (canonical == text) continue;
            if (shared == null) {
                try {
                    list.set(i, canonical);
                    continue;
                } catch (UnsupportedOperationException e) {
                    shared = list.toArray(new String[0]);
                }
            }
            shared[i] = canonical;
        }
        if (shared == null) return list;
        for (String text : shared) {
            if (text == null) return Collections.unmodifiableList(Arrays.asList(shared));
        }
        return list instanceof ImmutableList<?> ? ImmutableList.copyOf(shared) : List.of(shared);
    }

    public static <V> Map<String, V> internKeys(Map<String, V> map) {
        int size = map.size();
        if (size == 0 || !(map instanceof ImmutableMap<?, ?>)
                && map.getClass() != HashMap.class && map.getClass() != LinkedHashMap.class) return map;
        if (size > 8 && map.getClass() == HashMap.class) {
            int[] counts = new int[64];
            for (String key : map.keySet()) {
                int h = key == null ? 0 : key.hashCode();
                if (++counts[(h ^ (h >>> 16)) & 63] > 8) return map;
            }
        }
        String[] keys = new String[size];
        List<V> values = new ArrayList<>(size);
        int changed = 0;
        int i = 0;
        for (Map.Entry<String, V> entry : map.entrySet()) {
            String key = entry.getKey();
            keys[i] = key == null ? null : STRINGS.intern(key);
            if (keys[i] != key) changed++;
            values.add(entry.getValue());
            i++;
        }
        if (changed == 0) return map;
        if (map instanceof ImmutableMap<?, ?>) {
            ImmutableMap.Builder<String, V> builder = ImmutableMap.builderWithExpectedSize(size);
            for (int j = 0; j < size; j++) builder.put(keys[j], values.get(j));
            SHARED.add(changed);
            return builder.build();
        }
        map.clear();
        for (int j = 0; j < size; j++) map.put(keys[j], values.get(j));
        SHARED.add(changed);
        return map;
    }

    public static long sharedCount() {
        return SHARED.sum();
    }
}
