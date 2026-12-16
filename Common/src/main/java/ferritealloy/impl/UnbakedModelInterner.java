package ferritealloy.impl;

import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

public final class UnbakedModelInterner {
    private static final ConcurrentHashMap<Identifier, Identifier> IDS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<Material, Material> MATERIALS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, String> STRINGS = new ConcurrentHashMap<>();
    private static final LongAdder IDS_SEEN = new LongAdder();
    private static final LongAdder IDS_SHARED = new LongAdder();
    private static final LongAdder MATERIALS_SHARED = new LongAdder();
    private static final LongAdder STRINGS_SHARED = new LongAdder();

    private UnbakedModelInterner() {
    }

    public static Identifier id(Identifier id) {
        if (id == null) {
            return null;
        }
        IDS_SEEN.increment();
        Identifier known = IDS.putIfAbsent(id, id);
        if (known == null || known == id) {
            return id;
        }
        IDS_SHARED.increment();
        return known;
    }

    public static Material material(Material material) {
        if (material == null) {
            return null;
        }
        Identifier sprite = id(material.sprite());
        Material candidate = sprite == material.sprite() ? material : new Material(sprite, material.forceTranslucent());
        Material known = MATERIALS.putIfAbsent(candidate, candidate);
        if (known == null) {
            return candidate;
        }
        if (known != material) {
            MATERIALS_SHARED.increment();
        }
        return known;
    }

    public static String string(String value) {
        if (value == null) {
            return null;
        }
        String known = STRINGS.putIfAbsent(value, value);
        if (known == null || known == value) {
            return value;
        }
        STRINGS_SHARED.increment();
        return known;
    }

    public static void clear() {
        IDS.clear();
        MATERIALS.clear();
        STRINGS.clear();
    }

    public static long idsSeen() {
        return IDS_SEEN.sum();
    }

    public static long idsShared() {
        return IDS_SHARED.sum();
    }

    public static long materialsShared() {
        return MATERIALS_SHARED.sum();
    }

    public static long stringsShared() {
        return STRINGS_SHARED.sum();
    }
}
