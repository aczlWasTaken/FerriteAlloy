package ferritealloy.impl;

import com.google.common.collect.Interner;
import com.google.common.collect.Interners;
import net.minecraft.nbt.*;

import java.util.Map;
import java.util.concurrent.atomic.LongAdder;

public final class StructureTemplateNbt {
    private static final Interner<String> KEYS = Interners.newWeakInterner();
    private static final Interner<Tag> LEAVES = Interners.newWeakInterner();
    private static final LongAdder SHARED_KEYS = new LongAdder();
    private static final LongAdder SHARED_LEAVES = new LongAdder();

    private StructureTemplateNbt() {}

    public static void internTemplate(CompoundTag template) {
        internEntries(template.get("blocks"));
        internEntries(template.get("entities"));
    }

    private static void internEntries(Tag entries) {
        if (!(entries instanceof ListTag list)) return;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i) instanceof CompoundTag entry && entry.get("nbt") instanceof CompoundTag nbt) {
                CompoundTag shared = nbt.copy();
                internInPlace(shared);
                try {
                    entry.put("nbt", shared);
                } catch (UnsupportedOperationException e) {
                }
            }
        }
    }

    public static void internInPlace(CompoundTag tag) {
        int size = tag.size();
        if (size == 0) return;
        String[] keys = new String[size];
        Tag[] values = new Tag[size];
        int newKeys = 0;
        int i = 0;
        for (Map.Entry<String, Tag> entry : tag.entrySet()) {
            keys[i] = KEYS.intern(entry.getKey());
            if (keys[i] != entry.getKey()) newKeys++;
            values[i] = intern(entry.getValue());
            i++;
        }
        try {
            if (newKeys == 0) {
                i = 0;
                for (Map.Entry<String, Tag> entry : tag.entrySet()) {
                    if (entry.getValue() != values[i]) entry.setValue(values[i]);
                    i++;
                }
            } else {
                for (String key : keys) tag.remove(key);
                for (int j = 0; j < size; j++) tag.put(keys[j], values[j]);
                SHARED_KEYS.add(newKeys);
            }
        } catch (UnsupportedOperationException e) {
        }
    }

    private static void internInPlace(ListTag list) {
        for (int i = 0; i < list.size(); i++) {
            Tag element = list.get(i);
            Tag shared = intern(element);
            if (shared != element) list.set(i, shared);
        }
    }

    static Tag intern(Tag tag) {
        Tag shared = switch (tag) {
            case CompoundTag compound -> {
                internInPlace(compound);
                yield compound;
            }
            case ListTag list -> {
                internInPlace(list);
                yield list;
            }
            case StringTag string -> string.value().isEmpty() ? StringTag.valueOf("") : LEAVES.intern(string);
            case IntTag n -> cachedOrInterned(n, IntTag.valueOf(n.value()), IntTag.valueOf(n.value()));
            case LongTag n -> cachedOrInterned(n, LongTag.valueOf(n.value()), LongTag.valueOf(n.value()));
            case ShortTag n -> cachedOrInterned(n, ShortTag.valueOf(n.value()), ShortTag.valueOf(n.value()));
            case FloatTag n -> cachedOrInterned(n, FloatTag.valueOf(n.value()), FloatTag.valueOf(n.value()));
            case DoubleTag n -> cachedOrInterned(n, DoubleTag.valueOf(n.value()), DoubleTag.valueOf(n.value()));
            case ByteTag n -> ByteTag.valueOf(n.value());
            default -> tag;
        };
        if (shared != tag) SHARED_LEAVES.increment();
        return shared;
    }

    private static Tag cachedOrInterned(Tag tag, Tag first, Tag second) {
        return first == second && first.equals(tag) ? first : LEAVES.intern(tag);
    }

    public static long sharedKeys() {
        return SHARED_KEYS.sum();
    }

    public static long sharedLeaves() {
        return SHARED_LEAVES.sum();
    }
}
