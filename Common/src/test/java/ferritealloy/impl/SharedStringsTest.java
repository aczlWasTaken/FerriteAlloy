package ferritealloy.impl;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import net.minecraft.advancements.AdvancementRequirements;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

public class SharedStringsTest {
    private static String s(String text) {
        return new String(text.toCharArray());
    }

    @Test
    public void defaultNamespaceBecomesVanillasConstant() {
        String fresh = s("minecraft");
        assertNotSame(Identifier.DEFAULT_NAMESPACE, fresh);
        assertSame(Identifier.DEFAULT_NAMESPACE, SharedStrings.namespace(fresh));
        assertSame(Identifier.DEFAULT_NAMESPACE, SharedStrings.namespace(Identifier.DEFAULT_NAMESPACE));
        assertSame(Identifier.DEFAULT_NAMESPACE, SharedStrings.intern(s("minecraft")));
    }

    @Test
    public void equalNamespacesShareOneObject() {
        String first = s("somemod");
        String second = s("somemod");
        String shared = SharedStrings.namespace(first);
        assertEquals("somemod", shared);
        assertSame(shared, SharedStrings.namespace(second));
        assertNotSame(SharedStrings.namespace(s("othermod")), shared);
    }

    @Test
    public void nullAndEmptyStayAsTheyAre() {
        assertNull(SharedStrings.intern(null));
        assertNull(SharedStrings.localeCode(null));
        String empty = s("");
        assertSame(empty, SharedStrings.localeCode(empty));
        assertSame(SharedStrings.localeCode(s("Latn")), SharedStrings.localeCode(s("Latn")));
    }

    @Test
    public void changeableListsAreChangedInPlace() {
        seed("has_the_recipe", "has_item");
        List<String> list = new ArrayList<>(List.of(s("has_the_recipe"), s("has_item")));
        List<String> other = new ArrayList<>(List.of(s("has_the_recipe")));
        assertSame(list, SharedStrings.internAll(list));
        assertSame(other, SharedStrings.internAll(other));
        assertEquals(List.of("has_the_recipe", "has_item"), list);
        assertSame(list.get(0), other.get(0));
        assertSame(list, SharedStrings.internAll(list));
    }

    private static final List<String> SEEDS = new ArrayList<>();

    private static synchronized void seed(String... texts) {
        for (String text : texts) SEEDS.add(SharedStrings.intern(s(text)));
    }

    @Test
    public void firstCopyBecomesTheSharedOne() {
        String first = s("never_seen_before");
        assertSame(first, SharedStrings.intern(first));
        List<String> list = List.of(s("also_never_seen"));
        assertSame(list, SharedStrings.internAll(list));
    }

    @Test
    public void unchangeableListsAreCopiedWithTheirKind() {
        seed("a_criterion", "b_criterion", "c_criterion");
        List<String> plain = List.of(s("a_criterion"), s("b_criterion"));
        List<String> plainShared = SharedStrings.internAll(plain);
        assertNotSame(plain, plainShared);
        assertEquals(plain, plainShared);
        assertThrows(UnsupportedOperationException.class, () -> plainShared.set(0, "x"));

        List<String> guava = ImmutableList.of(s("a_criterion"), s("c_criterion"));
        List<String> guavaShared = SharedStrings.internAll(guava);
        assertInstanceOf(ImmutableList.class, guavaShared);
        assertEquals(guava, guavaShared);
        assertSame(plainShared.get(0), guavaShared.get(0));
        assertSame(guavaShared, SharedStrings.internAll(guavaShared));
    }

    @Test
    public void requirementsShareTheirNames() {
        seed("has_the_recipe", "has_planks", "has_log");
        AdvancementRequirements first = new AdvancementRequirements(List.of(
                List.of(s("has_the_recipe"), s("has_planks")),
                List.of(s("has_log"))
        ));
        AdvancementRequirements second = AdvancementRequirements.allOf(List.of(s("has_the_recipe"), s("has_log")));

        AdvancementRequirements sharedFirst = SharedStrings.requirements(first);
        AdvancementRequirements sharedSecond = SharedStrings.requirements(second);
        assertNotSame(first, sharedFirst);
        assertThrows(UnsupportedOperationException.class, () -> sharedFirst.requirements().get(0).set(0, "x"));
        assertEquals(first, sharedFirst);
        assertEquals(second, sharedSecond);
        assertSame(sharedFirst.requirements().get(0).get(0), sharedSecond.requirements().get(0).get(0));
        assertSame(sharedFirst.requirements().get(1).get(0), sharedSecond.requirements().get(1).get(0));
        assertSame(sharedFirst, SharedStrings.requirements(sharedFirst));
        assertSame(AdvancementRequirements.EMPTY, SharedStrings.requirements(AdvancementRequirements.EMPTY));
    }

    @Test
    public void guavaMapsAreRebuiltInTheSameOrder() {
        seed("zeta", "alpha", "mid");
        Map<String, Integer> decoded = ImmutableMap.of(s("zeta"), 1, s("alpha"), 2, s("mid"), 3);
        Map<String, Integer> shared = SharedStrings.internKeys(decoded);
        assertNotSame(decoded, shared);
        assertInstanceOf(ImmutableMap.class, shared);
        assertEquals(decoded, shared);
        assertEquals(List.copyOf(decoded.keySet()), List.copyOf(shared.keySet()));
        assertEquals(List.copyOf(decoded.values()), List.copyOf(shared.values()));
        String alpha = shared.keySet().stream().filter("alpha"::equals).findFirst().orElseThrow();
        assertSame(SharedStrings.intern(s("alpha")), alpha);
        assertSame(shared, SharedStrings.internKeys(shared));
    }

    @Test
    public void changeableMapsKeepTheirObjectAndIterationOrder() {
        HashMap<String, Integer> map = new HashMap<>();
        HashMap<String, Integer> reference = new HashMap<>();
        for (int i = 0; i < 200; i++) {
            seed("criterion_" + i);
            map.put(s("criterion_" + i), i);
            reference.put("criterion_" + i, i);
        }
        List<String> orderBefore = List.copyOf(map.keySet());
        assertEquals(List.copyOf(reference.keySet()), orderBefore);

        String someKeyBefore = map.keySet().iterator().next();
        assertSame(map, SharedStrings.internKeys(map));
        assertEquals(reference, map);
        assertEquals(orderBefore, List.copyOf(map.keySet()));
        for (String key : map.keySet()) assertSame(SharedStrings.intern(s(key)), key);
        assertNotSame(someKeyBefore, map.keySet().iterator().next(), "keys were replaced");

        seed("b", "a");
        LinkedHashMap<String, String> linked = new LinkedHashMap<>();
        linked.put(s("b"), "1");
        linked.put(s("a"), "2");
        assertSame(linked, SharedStrings.internKeys(linked));
        assertEquals(List.of("b", "a"), List.copyOf(linked.keySet()));
    }

    @Test
    public void otherUnchangeableMapsAreLeftAlone() {
        seed("only_key", "view_key");
        Map<String, Integer> plain = Map.of(s("only_key"), 1);
        assertSame(plain, SharedStrings.internKeys(plain));
        Map<String, Integer> view = Collections.unmodifiableMap(new HashMap<>(Map.of(s("view_key"), 1)));
        assertSame(view, SharedStrings.internKeys(view));
        assertEquals(Map.of("view_key", 1), view);
        Map<String, Integer> empty = Map.of();
        assertSame(empty, SharedStrings.internKeys(empty));
    }

    @Test
    public void collidingKeysKeepTheirOrder() {
        Map<String, Integer> map = new HashMap<>(64);
        for (int i = 0; i < 16; ++i) {
            StringBuilder key = new StringBuilder();
            for (int bit = 1; bit <= 8; bit *= 2) key.append((i & bit) == 0 ? "Aa" : "BB");
            seed(key.toString());
            map.put(key.toString(), i);
        }
        var keys = List.copyOf(map.keySet());
        assertSame(map, SharedStrings.internKeys(map));
        assertEquals(keys, List.copyOf(map.keySet()));
    }

    @Test
    public void identityKeysMustNotCollapse() {
        seed("duplicate");
        Map<String, Integer> map = new IdentityHashMap<>();
        String a = s("duplicate"), b = s("duplicate");
        map.put(a, 1);
        map.put(b, 2);
        assertSame(map, SharedStrings.internKeys(map));
        assertEquals(2, map.size());
        assertEquals(1, map.get(a));
        assertEquals(2, map.get(b));
    }

    @Test
    public void threadsAgreeOnOneObject() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Future<String>> results = new ArrayList<>();
            for (int i = 0; i < 64; i++) results.add(pool.submit(() -> SharedStrings.namespace(s("threaded_mod"))));
            String first = results.get(0).get();
            for (Future<String> result : results) assertSame(first, result.get());
        } finally {
            pool.shutdown();
        }
    }

    @Test
    public void sharedCountGrows() {
        long before = SharedStrings.sharedCount();
        SharedStrings.namespace(s("counted_mod"));
        SharedStrings.namespace(s("counted_mod"));
        assertTrue(SharedStrings.sharedCount() > before);
    }

    @Test
    public void namespaceCostIsSmall() {
        String[] namespaces = new String[64];
        namespaces[0] = "minecraft";
        for (int i = 1; i < namespaces.length; i++) namespaces[i] = "some_mod_" + i;
        String[] texts = new String[4096];
        Random random = new Random(1);
        for (int i = 0; i < texts.length; i++) {
            String namespace = random.nextInt(3) < 2 ? namespaces[0] : namespaces[1 + random.nextInt(63)];
            texts[i] = namespace + ":block/some_path_" + random.nextInt(1000);
        }
        double substring = 0, shared = 0, parse = 0;
        for (int round = 0; round < 5; round++) {
            substring = time(texts, text -> text.substring(0, text.indexOf(':')).length());
            shared = time(texts, text -> SharedStrings.namespace(text.substring(0, text.indexOf(':'))).length());
            parse = time(texts, text -> Identifier.parse(text).getPath().length());
        }
        System.out.printf(Locale.ROOT, "substring %.1f ns, substring + shared namespace %.1f ns (+%.1f), " +
                "Identifier.parse %.1f ns%n", substring, shared, shared - substring, parse);
        assertTrue(shared - substring < 1000, "sharing a namespace took " + (shared - substring) + " ns");
    }

    private interface Work {
        int run(String text);
    }

    private static double time(String[] texts, Work work) {
        int calls = 2_000_000;
        long sink = 0;
        long start = System.nanoTime();
        for (int i = 0; i < calls; i++) sink += work.run(texts[i & (texts.length - 1)]);
        long elapsed = System.nanoTime() - start;
        if (sink == 42) System.out.println();
        return (double) elapsed / calls;
    }
}
