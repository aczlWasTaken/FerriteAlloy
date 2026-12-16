package ferritealloy.impl;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

@SuppressWarnings("removal")
public class StructureTemplateNbtTest {
    private static String s(String text) {
        return new String(text.toCharArray());
    }

    private static CompoundTag jigsaw() {
        CompoundTag tag = new CompoundTag();
        tag.put(s("id"), StringTag.valueOf(s("minecraft:jigsaw")));
        tag.put(s("pool"), StringTag.valueOf(s("minecraft:village/plains/houses")));
        tag.put(s("joint"), StringTag.valueOf(s("rollable")));
        tag.put(s("empty"), StringTag.valueOf(""));
        tag.put(s("placement_priority"), new IntTag(5));
        tag.put(s("big"), new IntTag(123_456));
        tag.put(s("long"), new LongTag(9_000_000_000L));
        tag.put(s("float"), new FloatTag(0.5f));
        tag.put(s("negativeZero"), new DoubleTag(-0.0));
        tag.put(s("flag"), ByteTag.valueOf(true));
        CompoundTag nested = new CompoundTag();
        nested.put(s("text"), StringTag.valueOf(s("hello")));
        tag.put(s("front_text"), nested);
        ListTag messages = new ListTag();
        messages.add(StringTag.valueOf(s("line")));
        messages.add(StringTag.valueOf(s("line")));
        CompoundTag inList = new CompoundTag();
        inList.put(s("text"), StringTag.valueOf(s("hello")));
        messages.add(inList);
        tag.put(s("messages"), messages);
        tag.put(s("data"), new IntArrayTag(new int[]{1, 2, 3}));
        return tag;
    }

    private static String key(CompoundTag tag, String text) {
        for (String key : tag.keySet()) {
            if (key.equals(text)) return key;
        }
        throw new AssertionError("no key " + text);
    }

    @Test
    public void sharesKeysAndLeavesOfEqualTrees() {
        CompoundTag a = jigsaw(), b = jigsaw();
        CompoundTag before = a.copy();
        StructureTemplateNbt.internInPlace(a);
        StructureTemplateNbt.internInPlace(b);
        assertEquals(before, a);
        assertEquals(before, b);
        for (String key : List.of("id", "pool", "joint", "big", "long", "float", "negativeZero", "messages", "data")) {
            assertSame(key(a, key), key(b, key), key);
        }
        for (String key : List.of("id", "pool", "joint", "big", "long", "float", "negativeZero")) {
            assertSame(a.get(key), b.get(key), key);
        }
        CompoundTag nestedA = a.getCompoundOrEmpty("front_text"), nestedB = b.getCompoundOrEmpty("front_text");
        assertSame(key(nestedA, "text"), key(nestedB, "text"));
        assertSame(nestedA.get("text"), nestedB.get("text"));
        ListTag listA = a.getListOrEmpty("messages"), listB = b.getListOrEmpty("messages");
        assertSame(listA.get(0), listA.get(1));
        assertSame(listA.get(0), listB.get(0));
        assertSame(nestedA.get("text"), ((CompoundTag) listB.get(2)).get("text"));
    }

    @Test
    public void usesVanillaInstancesForCachedValues() {
        CompoundTag tag = jigsaw();
        StructureTemplateNbt.internInPlace(tag);
        assertSame(IntTag.valueOf(5), tag.get("placement_priority"));
        assertSame(StringTag.valueOf(""), tag.get("empty"));
        assertSame(ByteTag.valueOf(true), tag.get("flag"));
        assertEquals(new DoubleTag(-0.0), tag.get("negativeZero"));
        assertNotSame(DoubleTag.valueOf(0.0), tag.get("negativeZero"));
    }

    @Test
    public void neverSharesMutableTags() {
        CompoundTag a = jigsaw(), b = jigsaw();
        StructureTemplateNbt.internInPlace(a);
        StructureTemplateNbt.internInPlace(b);
        CompoundTag bBefore = b.copy();
        assertNotSame(a.get("front_text"), b.get("front_text"));
        assertNotSame(a.get("messages"), b.get("messages"));
        assertNotSame(a.get("data"), b.get("data"));
        assertNotSame(a.getListOrEmpty("messages").get(2), b.getListOrEmpty("messages").get(2));

        a.putString("pool", "changed");
        a.remove("joint");
        a.getCompoundOrEmpty("front_text").putString("text", "changed");
        a.getListOrEmpty("messages").set(0, StringTag.valueOf("changed"));
        a.getListOrEmpty("messages").add(StringTag.valueOf("added"));
        ((CompoundTag) a.getListOrEmpty("messages").get(2)).putInt("extra", 1);
        ((IntArrayTag) a.get("data")).getAsIntArray()[0] = 42;
        assertEquals(bBefore, b);
    }

    @Test
    public void keepsIterationOrder() {
        CompoundTag tag = new CompoundTag();
        for (String key : List.of("BB", "zeta", "Aa", "AaBB", "alpha", "BBBB", "AaAa", "x", "y", "z", "id", "pos")) {
            tag.put(s(key), StringTag.valueOf(s("v" + key)));
        }
        for (int i = 0; i < 30; i++) tag.put(s("k" + i), new IntTag(100_000 + i));
        List<String> order = new ArrayList<>(tag.keySet());
        CompoundTag before = tag.copy();
        StructureTemplateNbt.internInPlace(tag);
        assertEquals(order, new ArrayList<>(tag.keySet()));
        assertEquals(before, tag);
        CompoundTag again = tag.copy();
        StructureTemplateNbt.internInPlace(again);
        assertEquals(order, new ArrayList<>(again.keySet()));
    }

    @Test
    public void leavesImmutableCompoundsAlone() throws ReflectiveOperationException {
        Constructor<CompoundTag> constructor = CompoundTag.class.getDeclaredConstructor(Map.class);
        constructor.setAccessible(true);
        StringTag value = StringTag.valueOf(s("wrapped"));
        CompoundTag wrapper = constructor.newInstance(Map.of(s("key"), value));
        CompoundTag parent = new CompoundTag();
        parent.put(s("wrapper"), wrapper);
        StructureTemplateNbt.internInPlace(parent);
        assertSame(wrapper, parent.get("wrapper"));
        assertSame(value, wrapper.get("key"));
    }

    private static CompoundTag template() {
        CompoundTag template = new CompoundTag();
        ListTag palette = new ListTag();
        CompoundTag state = new CompoundTag();
        state.put(s("Name"), StringTag.valueOf(s("minecraft:jigsaw")));
        palette.add(state);
        template.put(s("palette"), palette);
        ListTag blocks = new ListTag();
        for (int i = 0; i < 3; i++) {
            CompoundTag block = new CompoundTag();
            block.put(s("state"), IntTag.valueOf(0));
            if (i != 1) block.put(s("nbt"), jigsaw());
            blocks.add(block);
        }
        template.put(s("blocks"), blocks);
        ListTag entities = new ListTag();
        CompoundTag entity = new CompoundTag();
        CompoundTag entityNbt = new CompoundTag();
        entityNbt.put(s("id"), StringTag.valueOf(s("minecraft:armor_stand")));
        entity.put(s("nbt"), entityNbt);
        entities.add(entity);
        template.put(s("entities"), entities);
        return template;
    }

    @Test
    public void internsTheNbtTemplatesKeep() {
        CompoundTag a = template(), b = template();
        CompoundTag before = a.copy();
        CompoundTag originalNbt = a.getListOrEmpty("blocks").getCompoundOrEmpty(0).getCompoundOrEmpty("nbt");
        String originalKey = key(originalNbt, "pool");
        Tag originalValue = originalNbt.get("pool");
        StructureTemplateNbt.internTemplate(a);
        StructureTemplateNbt.internTemplate(b);
        assertEquals(before, a);
        CompoundTag nbtA = a.getListOrEmpty("blocks").getCompoundOrEmpty(0).getCompoundOrEmpty("nbt");
        CompoundTag nbtB = b.getListOrEmpty("blocks").getCompoundOrEmpty(2).getCompoundOrEmpty("nbt");
        assertSame(key(nbtA, "pool"), key(nbtB, "pool"));
        assertSame(nbtA.get("pool"), nbtB.get("pool"));
        assertNotSame(originalNbt, nbtA);
        assertEquals(originalNbt, nbtA);
        assertSame(originalKey, key(originalNbt, "pool"));
        assertSame(originalValue, originalNbt.get("pool"));
        CompoundTag entityA = a.getListOrEmpty("entities").getCompoundOrEmpty(0).getCompoundOrEmpty("nbt");
        CompoundTag entityB = b.getListOrEmpty("entities").getCompoundOrEmpty(0).getCompoundOrEmpty("nbt");
        assertSame(entityA.get("id"), entityB.get("id"));
        CompoundTag stateA = a.getListOrEmpty("palette").getCompoundOrEmpty(0);
        CompoundTag stateB = b.getListOrEmpty("palette").getCompoundOrEmpty(0);
        assertNotSame(key(stateA, "Name"), key(stateB, "Name"));
        assertNotSame(stateA.get("Name"), stateB.get("Name"));
    }

    private static StructureTemplate loadVillageHouse(String name) throws IOException {
        String path = "/data/minecraft/structure/village/plains/houses/" + name + ".nbt";
        CompoundTag tag;
        try (InputStream in = StructureTemplateNbtTest.class.getResourceAsStream(path)) {
            assertNotNull(in, path);
            tag = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
        }
        StructureTemplateNbt.internTemplate(tag);
        StructureTemplate template = new StructureTemplate();
        template.load(BuiltInRegistries.BLOCK, tag);
        return template;
    }

    @Test
    public void vanillaTemplatesKeepTheSharedCopies() throws IOException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        StructureTemplate first = loadVillageHouse("plains_small_house_1");
        StructureTemplate second = loadVillageHouse("plains_small_house_2");
        List<StructureBlockInfo> a = first.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), Blocks.JIGSAW);
        List<StructureBlockInfo> b = second.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), Blocks.JIGSAW);
        assertFalse(a.isEmpty());
        assertFalse(b.isEmpty());
        CompoundTag nbtA = a.getFirst().nbt(), nbtB = b.getFirst().nbt();
        assertNotNull(nbtA);
        assertNotNull(nbtB);
        int sharedKeys = 0, sharedValues = 0;
        for (String key : nbtA.keySet()) {
            if (!nbtB.contains(key)) continue;
            assertSame(key, key(nbtB, key), key);
            sharedKeys++;
            Tag valueA = nbtA.get(key), valueB = nbtB.get(key);
            if (valueA instanceof StringTag && valueA.equals(valueB)) {
                assertSame(valueA, valueB, key);
                sharedValues++;
            }
        }
        assertTrue(sharedKeys >= 4, "jigsaw keys in common: " + sharedKeys);
        assertTrue(sharedValues >= 1, "equal jigsaw string values: " + sharedValues);
    }

    @Test
    public void threadsAgreeOnSharedInstances() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            List<Future<List<CompoundTag>>> futures = new ArrayList<>();
            for (int t = 0; t < 4; t++) {
                futures.add(pool.submit(() -> {
                    List<CompoundTag> trees = new ArrayList<>();
                    for (int i = 0; i < 200; i++) {
                        CompoundTag tag = jigsaw();
                        StructureTemplateNbt.internInPlace(tag);
                        trees.add(tag);
                    }
                    return trees;
                }));
            }
            List<CompoundTag> all = new ArrayList<>();
            for (Future<List<CompoundTag>> future : futures) all.addAll(future.get());
            CompoundTag first = all.getFirst();
            for (CompoundTag tag : all) {
                assertSame(key(first, "pool"), key(tag, "pool"));
                assertSame(first.get("pool"), tag.get("pool"));
                assertSame(first.get("big"), tag.get("big"));
                assertEquals(first, tag);
            }
        } finally {
            pool.shutdown();
        }
    }
}
