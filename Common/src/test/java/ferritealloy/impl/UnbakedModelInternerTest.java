package ferritealloy.impl;

import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

public class UnbakedModelInternerTest {
    @BeforeEach
    @AfterEach
    void clean() {
        UnbakedModelInterner.clear();
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("mod", path);
    }

    @Test
    void equalIdsBecomeOneObjectAndCountOnlyWhenReplaced() {
        long shared = UnbakedModelInterner.idsShared();
        Identifier first = id("block/cube_all");
        Identifier second = id("block/cube_all");
        assertNotSame(first, second);
        assertSame(first, UnbakedModelInterner.id(first));
        assertSame(first, UnbakedModelInterner.id(second));
        assertSame(first, UnbakedModelInterner.id(first));
        assertEquals(shared + 1, UnbakedModelInterner.idsShared());
        assertNotSame(first, UnbakedModelInterner.id(id("block/cube")));
        assertNull(UnbakedModelInterner.id(null));
    }

    @Test
    void materialsShareTheirSpriteIdAndAreOneObjectPerSpriteAndTranslucency() {
        Identifier sprite = id("block/stone");
        Material a = new Material(id("block/stone"), false);
        Material b = new Material(id("block/stone"), false);
        Material translucent = new Material(id("block/stone"), true);
        Material canonical = UnbakedModelInterner.material(a);
        assertSame(a, canonical, "the first material of its kind is kept as it is");
        assertSame(a, UnbakedModelInterner.material(b));
        Material other = UnbakedModelInterner.material(translucent);
        assertNotSame(a, other);
        assertTrue(other.forceTranslucent());
        assertSame(a.sprite(), other.sprite(), "different materials still share the sprite id");
        assertEquals(sprite, other.sprite());
        assertNull(UnbakedModelInterner.material(null));
    }

    @Test
    void stringsAreShared() {
        String first = new String("#all");
        String second = new String("#all");
        assertSame(first, UnbakedModelInterner.string(first));
        assertSame(first, UnbakedModelInterner.string(second));
        assertNull(UnbakedModelInterner.string(null));
    }

    @Test
    void clearForgetsTheTablesButNotTheObjects() {
        Identifier first = id("block/a");
        UnbakedModelInterner.id(first);
        UnbakedModelInterner.clear();
        Identifier later = id("block/a");
        assertSame(later, UnbakedModelInterner.id(later), "an emptied table starts over");
        assertEquals(first, later);
    }

    @Test
    void parallelParsingEndsWithOneInstancePerId() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Future<Identifier[]>> results = new ArrayList<>();
            for (int t = 0; t < 8; t++) {
                results.add(pool.submit(() -> {
                    Identifier[] out = new Identifier[200];
                    for (int i = 0; i < out.length; i++) {
                        out[i] = UnbakedModelInterner.id(id("block/m" + i));
                    }
                    return out;
                }));
            }
            Identifier[] reference = results.get(0).get();
            for (Future<Identifier[]> result : results) {
                Identifier[] ids = result.get();
                for (int i = 0; i < ids.length; i++) {
                    assertSame(reference[i], ids[i]);
                }
            }
        } finally {
            pool.shutdownNow();
        }
    }
}
