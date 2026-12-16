package ferritealloy.gui;

import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteConfig.Option;

import java.util.List;

public final class OptionCatalog {
    public enum Section {
        CORE("Core"),
        ALLOY("Alloy");

        public final String title;

        Section(String title) {
            this.title = title;
        }
    }

    public enum Tier {
        DANGEROUS("Dangerous", "Could damage worlds or saved data if something goes wrong. Off unless you turn them on."),
        RISKY("Risky", "Experimental or barely tested. Could crash the game or cause glitches with some mods. Off unless" +
                " you turn them on."),
        CAUTIOUS("Cautious", "Tested, but they trade something away or can conflict with certain kinds of mods. Turn" +
                " one off if a mod misbehaves."),
        SAFE("Safe", "No known way for these to break anything.");

        public final String title;
        public final String description;

        Tier(String title, String description) {
            this.title = title;
            this.description = description;
        }

        public boolean needsWarning() {
            return this == DANGEROUS || this == RISKY;
        }
    }

    public record Entry(Option option, String name, Section section, Tier tier, String risk) {}

    private static final List<Entry> ENTRIES = List.of(
            new Entry(FerriteConfig.NEIGHBOR_LOOKUP, "Compact block state neighbors", Section.CORE, Tier.SAFE,
                    "Part of FerriteCore's defaults for years."),
            new Entry(FerriteConfig.PROPERTY_MAP, "Compact block state properties", Section.CORE, Tier.SAFE,
                    "Part of FerriteCore's defaults for years."),
            new Entry(FerriteConfig.DEDUP_BLOCKSTATE_CACHE, "Shared block state shapes", Section.CORE, Tier.SAFE,
                    "Part of FerriteCore's defaults for years."),
            new Entry(FerriteConfig.DATACOMPONENTS, "Compact item data", Section.CORE, Tier.SAFE,
                    "Part of FerriteCore's defaults for years."),
            new Entry(FerriteConfig.THREADING_DETECTOR, "Small chunk threading detector", Section.CORE, Tier.CAUTIOUS,
                    "A mod with a chunk-locking bug crashes right away, with a message that names the cause, where" +
                            " vanilla would freeze forever. FerriteCore keeps its version of this off; FerriteAlloy" +
                            " rewrote it and turns it on."),
            new Entry(FerriteConfig.COMPACT_FAST_MAP, "Extra-compact block states", Section.CORE, Tier.CAUTIOUS,
                    "Saves a little more memory, but makes every block state lookup slightly slower."),

            new Entry(FerriteConfig.MODEL_CUBE_DEDUP, "Shared entity model cubes", Section.ALLOY, Tier.SAFE,
                    "Only a mod that edits entity model geometry in place after it is built could notice."),
            new Entry(FerriteConfig.COMPACT_UNIFONT, "Compact Unicode font", Section.ALLOY, Tier.SAFE,
                    "Only changes how the fallback font's glyphs are stored."),
            new Entry(FerriteConfig.SHARE_STRUCTURE_TEMPLATE_BLOCKS, "Shared structure template blocks", Section.ALLOY,
                    Tier.SAFE, "Only a mod that edits loaded structure templates in place could notice."),
            new Entry(FerriteConfig.INTERN_STRUCTURE_POSITIONS, "Exact structure template positions", Section.ALLOY,
                    Tier.SAFE, "Only a mod that edits loaded structure templates in place could notice."),
            new Entry(FerriteConfig.LAZY_CODEC_COMPRESSORS, "Lazy codec caches", Section.ALLOY, Tier.SAFE,
                    "Only a mod that reads the game's codec internals by reflection could notice."),
            new Entry(FerriteConfig.INTERN_CLIMATE_PARAMETERS, "Shared climate ranges", Section.ALLOY, Tier.SAFE,
                    "The shared ranges never change after world generation sets them up."),
            new Entry(FerriteConfig.SHARE_OCCLUSION_FACES, "Shared occlusion faces", Section.ALLOY, Tier.SAFE,
                    "Every block state is checked before it shares; mods with their own shape types are skipped."),
            new Entry(FerriteConfig.SMALL_CHUNK_BUILD_BUFFERS, "Small chunk build buffers", Section.ALLOY, Tier.SAFE,
                    "A chunk that needs more room grows its buffer the way vanilla grows its other buffers. Saves" +
                            " nothing with Sodium, which builds chunks its own way."),
            new Entry(FerriteConfig.SMALL_CHUNK_MESH_HEAPS, "Small chunk mesh heaps", Section.ALLOY, Tier.SAFE,
                    "When the drawn chunks need more room, the game adds another block the way it does at high" +
                            " render distances in vanilla; with smaller blocks that happens more often, which costs a" +
                            " moment of graphics driver work each time. Every chunk still fits in an empty block."),
            new Entry(FerriteConfig.REMOVE_BIOME_TEMPERATURE_CACHE, "No biome temperature cache", Section.ALLOY,
                    Tier.SAFE, "Gives the same temperatures, so snow, ice and rain end up where they did. Working" +
                            " them out each time is no slower than the cache in most biomes and slightly slower in" +
                            " frozen oceans, while new chunks are generated."),
            new Entry(FerriteConfig.COMPACT_IMPOSTER_CHUNKS, "Compact chunk wrappers", Section.ALLOY, Tier.CAUTIOUS,
                    "The game itself never uses the wrapper's own empty copy. A mod that reads or writes that copy" +
                            " directly, instead of through the game's methods, would now reach the real chunk."),
            new Entry(FerriteConfig.COMPACT_EMPTY_CHUNK_COLLECTIONS, "Compact empty chunk collections",
                    Section.ALLOY, Tier.SAFE, "Only changes how much room these lists start with; they grow the way" +
                            " vanilla's do when a chunk needs more. The game window may go through a chunk's block" +
                            " entities in a different order, which only changes which animation or particle comes" +
                            " first. Saves less with Lithium, which already replaces some of these lists."),
            new Entry(FerriteConfig.BAKED_QUAD_DEDUP, "Shared model faces", Section.ALLOY, Tier.CAUTIOUS,
                    "A model or rendering mod that attaches its own data to a model face after it is built would see" +
                            " that data on every equal face."),
            new Entry(FerriteConfig.COLLAPSE_UNIFORM_LIGHT, "Compact uniform light", Section.ALLOY, Tier.CAUTIOUS,
                    "Changes how light data is stored. A mod that replaces the light engine and writes light its own" +
                            " way could conflict."),
            new Entry(FerriteConfig.COLLAPSE_UPDATED_LIGHT, "Compact newly lit sections", Section.ALLOY, Tier.CAUTIOUS,
                    "Changes how light data is stored, like \"Compact uniform light\": a mod that replaces the light" +
                            " engine could conflict. Saves more the more you explore."),
            new Entry(FerriteConfig.SHARE_SINGLE_VALUE_CONTAINERS, "Shared single-block sections", Section.ALLOY,
                    Tier.CAUTIOUS, "A chunk mod with its own palette code (for example C2ME) could change every" +
                            " chunk section that shares a palette."),
            new Entry(FerriteConfig.LAZY_DATA_FIXER_TYPES, "Lazy data fixer", Section.ALLOY, Tier.CAUTIOUS,
                    "The first upgrade of old data (an old world, older mod structures) takes longer than in vanilla," +
                            " which can cause a short hitch. Upgrading a world from an older game version hasn't" +
                            " been tested in game yet."),
            new Entry(FerriteConfig.RELEASE_MIXIN_COPIES, "Release Mixin copies", Section.ALLOY, Tier.CAUTIOUS,
                    "Relies on how Mixin works internally. It checks this at startup and does nothing if Mixin has" +
                            " changed."),
            new Entry(FerriteConfig.SHARE_SINGLEPLAYER_CHUNKS, "Shared singleplayer chunks", Section.ALLOY,
                    Tier.CAUTIOUS, "A mod that writes chunk data its own way could make the window and the built-in" +
                            " server disagree (ghost blocks), and a client-side mod could then change the saved world."),
            new Entry(FerriteConfig.SHARE_SINGLEPLAYER_LIGHT, "Shared singleplayer light", Section.ALLOY,
                    Tier.CAUTIOUS, "A mod that replaces the light engine and writes light its own way could make the" +
                            " window show wrong light."),
            new Entry(FerriteConfig.CLEAR_IDLE_DATA_FIXER_CACHES, "Clear idle data fixer caches", Section.ALLOY,
                    Tier.CAUTIOUS, "The data fixer upgrades data saved by older versions (mod structures, old" +
                            " worlds) and keeps everything it worked out for the rest of the session. This empties" +
                            " those caches after 30 seconds without upgrades. The next upgrade of old data has to" +
                            " work it out again, which can take a moment: expect a short hitch or a slower first" +
                            " structure when exploring, worse with many structure mods. Upgraded data comes out the" +
                            " same either way.\n\nA mod that reads these internal caches itself could break. It" +
                            " only saves memory when old data was upgraded: about 200-280 MB in a new world with 108" +
                            " mods; with vanilla content about nothing."),
            new Entry(FerriteConfig.INTERN_STRUCTURE_TEMPLATE_NBT, "Shared structure template data", Section.ALLOY,
                    Tier.RISKY, "This is a prototype. Its tests and a benchmark pass, but nobody has played a world" +
                            " with it yet.\n\nIt changes the block entity and entity data that loaded structure" +
                            " templates keep (chest loot tables, jigsaw blocks, spawners and mobs in villages, ruins" +
                            " and mod structures). A mod that expects that data to be a separate copy for every" +
                            " template could crash while generating a structure, or place structures with the wrong" +
                            " contents.\n\nOnly structures generated while it is on can be affected. It saves up to" +
                            " about 17-37 MB, and only after many kinds of structures have been loaded."),
            new Entry(FerriteConfig.EVICT_IDLE_STRUCTURE_TEMPLATES, "Evict idle structure templates", Section.ALLOY,
                    Tier.RISKY, "This is a prototype. Its tests and a benchmark pass, but nobody has played a world" +
                            " with it yet.\n\nThe game keeps every structure template (the building blocks of" +
                            " villages, ruins and mod structures) it has loaded until you leave the world. This drops" +
                            " templates that haven't been used for 5 minutes; when a structure needs one again it is" +
                            " read from its file again, which can cause a short hitch, for example when you come back" +
                            " to a woodland mansion or an end city. Templates you changed with a structure block are" +
                            " never dropped.\n\nA mod that changes templates in memory in its own way could lose" +
                            " those changes, and a structure file replaced while the game runs is picked up earlier" +
                            " than in vanilla. It saves memory only after exploring: from almost nothing in a new" +
                            " world up to about 160 MB with 108 mods once every structure was loaded."),
            new Entry(FerriteConfig.DROP_FINISHED_NOISE_CHUNKS, "Drop finished terrain noise", Section.ALLOY,
                    Tier.RISKY, "This is a prototype. Its tests and a benchmark pass, but nobody has played a world" +
                            " with it yet.\n\nChunks at the edge of the loaded area that are partly" +
                            " generated forget their terrain noise caches once caves are carved; vanilla never uses" +
                            " them after that step. A world generation mod that reads them later gets them rebuilt," +
                            " which costs some time while generating new chunks but gives the same terrain. A mod" +
                            " that reads another chunk's noise caches from a different thread (already unsafe in" +
                            " vanilla) could crash.\n\nOnly matters while new chunks are being generated; it saves" +
                            " about 18-32 MB at render distance 8 and more at higher ones (31 MB at 16 with vanilla" +
                            " content)."),
            new Entry(FerriteConfig.DROP_NOISE_CHUNKS_AFTER_BIOMES, "Drop terrain noise earlier", Section.ALLOY,
                    Tier.RISKY, "This is a prototype. Its tests pass and a benchmark ran, but nobody has played a" +
                            " world with it yet. It only works together with \"Drop finished terrain noise\".\n\n" +
                            "Frees the terrain noise caches of the outermost ring of partly generated chunks too," +
                            " about 9-20 MB at render distance 8 and 15 MB at 16. The price: every new chunk builds" +
                            " those caches twice (about 3 ms of CPU per chunk), so generating terrain takes a bit" +
                            " more CPU. Chunks next to" +
                            " old-version chunks keep their caches, so blended terrain stays exactly as it was.\n\n" +
                            "Only matters while new chunks are being generated."),
            new Entry(FerriteConfig.LAZY_BLOCK_STATE_MODELS, "Lazy block models", Section.ALLOY, Tier.RISKY,
                    "This is a prototype. Its tests pass and a benchmark ran, but nobody has played a world with it" +
                            " yet. Only for big mod sets: it saves about 15 MB with 108 mods and costs about 3 MB" +
                            " without mods, because the unbaked models it keeps cost more than the few block models it" +
                            " doesn't bake (\"Share lazy model ids\" saves about 17 MB more on top).\n\nThe model of a" +
                            " block state is baked the" +
                            " first time something needs it, often while chunks are being drawn, instead of when" +
                            " resources load. Mods that read the list of all baked block models only see the ones" +
                            " baked so far, mods that change models while they are baked (Continuity, for example)" +
                            " now do it during play, and a model that fails to bake only shows up as missing when" +
                            " its block is first seen. Can cause short hitches when many new kinds of blocks come" +
                            " into view at once.\n\nDoes nothing when MoreCulling is installed, which bakes every" +
                            " model anyway."),
            new Entry(FerriteConfig.SHARE_LAZY_MODEL_IDS, "Share lazy model ids", Section.ALLOY, Tier.RISKY,
                    "This is a prototype. Its tests pass, but nobody has played a world with it yet. It only works" +
                            " together with \"Lazy block models\".\n\nThe block model definitions that \"Lazy block models\" keeps in" +
                            " memory contain the same model names and rotations tens of thousands of times; this makes" +
                            " equal ones share one copy, which saves some memory on top of it (about 17 MB with 108 mods, 10 MB with the launcher's memory flags; with vanilla content it removes most of the small cost of \"Lazy block models\")." +
                            " Mods that add their own kind of block model definition are left alone. Models are baked" +
                            " exactly as before."),
            new Entry(FerriteConfig.RELEASE_MIXIN_SOURCES, "Release finished mixin code", Section.ALLOY,
                    Tier.RISKY, "This is a prototype. Its tests and a benchmark pass, but nobody has played a world" +
                            " with it yet.\n\nMixin keeps the bytecode of every mod's mixins for the whole session." +
                            " This replaces a mixin's copy by a small compressed one once it has been applied to" +
                            " every class it targets; if Mixin needs it again later (a class transformed a second" +
                            " time) it is unpacked again, with the same content. It relies on how Mixin works" +
                            " internally and does nothing if Mixin has changed.\n\nOnly matters with many mods" +
                            " (about 6-7 MB with 108 mods, nothing with vanilla content)."),
            new Entry(FerriteConfig.RELEASE_SPRITE_PIXELS, "Release sprite pixels", Section.ALLOY, Tier.RISKY,
                    "This is a prototype. Its tests pass and a short benchmark ran, but nobody has played a world" +
                            " with it yet.\n\nAfter block, item and other textures are sent to the graphics card," +
                            " the game keeps a copy of their pixels in memory outside the Java heap. This frees that" +
                            " copy for every texture that isn't animated (about 19.5 MB with 108 mods, 11 MB with" +
                            " vanilla content, more with high-resolution resource packs) and keeps only a small map" +
                            " of which pixels are transparent, about 1 MB of Java heap, which is all the game still" +
                            " asks about them. The saving is outside the Java heap figure on the F3 screen. On its" +
                            " own the freed memory stays reserved inside the game; together with \"Return unused" +
                            " native memory\" the game's total memory use drops by about 29 MB more with 108 mods." +
                            "\n\nA mod that reads" +
                            " texture pixels after loading would crash or log errors. Does nothing when MoreCulling is" +
                            " installed, which does that."),
            new Entry(FerriteConfig.PURGE_NATIVE_MEMORY_AFTER_LOAD, "Return unused native memory", Section.ALLOY,
                    Tier.RISKY, "This is a prototype. Its tests pass, but nobody has played a world with it yet." +
                            "\n\nWhile resources load, the game allocates a lot of memory outside the Java heap and" +
                            " frees much of it again, but the allocator it uses (jemalloc) keeps the freed memory" +
                            " reserved instead of giving it back to the system. This makes it give it back once" +
                            " loading is done (startup, F3+T, resource pack changes), which takes a few milliseconds." +
                            " About 50 MB less total memory in a world with 108 mods and 41 MB with vanilla content;" +
                            " it is also what lets \"Release sprite pixels\" lower the game's total memory use (78 MB" +
                            " for both with 108 mods).\n\nThe saving shows in Task Manager, not in the Java heap" +
                            " figure on the F3 screen."),
            new Entry(FerriteConfig.SHARE_BLOCKSTATE_CACHES, "Shared block state caches", Section.ALLOY,
                    Tier.CAUTIOUS, "Block states with identical collision data share one cache object. A mod that" +
                            " changes the fields of a block state's cache after the game builds it (through its own" +
                            " mixin) would change every state that shares it. Saves about 2 MiB with 108 mods," +
                            " less on vanilla content. Needs \"Shared block state shapes\"."),
            new Entry(FerriteConfig.INTERN_REPEATED_STRINGS, "Shared repeated texts", Section.ALLOY, Tier.RISKY,
                    "It shares equal copies of identifier namespaces, advancement criterion names and the" +
                            " locale codes of the game's text library. Texts can't change, so only code that checks" +
                            " whether two texts are the same object could notice, and it would only find more of" +
                            " them the same. Creating an identifier gets a little slower.\n\nIt saves about 1-3 MB" +
                            " with many mods (less with the official launcher's settings, which already share the" +
                            " characters of equal texts), about 0.5-1 MB without mods."),
            new Entry(FerriteConfig.AGGRESSIVE_MEMORY_RECLAMATION, "Aggressive memory reclamation",
                    Section.ALLOY, Tier.RISKY, "Changes how the whole game budgets memory. ZGC can collect more" +
                    " often, and G1 can keep less memory in reserve. After large releases the game may request a" +
                    " collection. This can cause pauses, higher CPU usage or slower loading when memory is needed" +
                    " again. Also returns unused native allocator pages after loading or leaving a world." +
                    "\n\nWith the official launcher's settings it keeps up to about 2 GB less memory in use" +
                    " with light content, much less after long exploration with many mods. Task Manager's" +
                    " default Memory column doesn't show it there (that collector's memory counts as shared)." +
                    " Does nothing if you set these collector options yourself. Restart with this off to" +
                    " restore normal behavior."),
            new Entry(FerriteConfig.COMPACT_PENDING_TICKS, "Compact pending updates", Section.ALLOY, Tier.RISKY,
                    "A loaded chunk that doesn't tick yet (beyond the simulation distance) keeps the block and" +
                            " fluid updates it was saved with, in the same order, as compact arrays instead of one" +
                            " object each, and builds its duplicate check for them only when it is first needed." +
                            " Saving such a chunk briefly creates the objects again. A mod that changes a chunk's" +
                            " saved update list in place would fail.\n\nSaves the most at high render distances" +
                            " with a mod like C2ME, little at render distance 8. With Lithium only the compact" +
                            " arrays apply (Lithium already replaces the duplicate check)."),
            new Entry(FerriteConfig.REMOVE_MEMORY_RESERVE, "Remove the out-of-memory reserve", Section.ALLOY,
                    Tier.DANGEROUS, "Vanilla keeps 10 MB of memory spare so that, when the game runs out of memory," +
                            " it can free it, save the world and show the out-of-memory screen. Without it, running" +
                            " out of memory may crash the game without that screen and without saving, which can" +
                            " lose progress or corrupt a world that was being saved. It only saves about 10 MB. Give" +
                            " the game more memory instead if you ever see an out-of-memory screen.")
    );

    private OptionCatalog() {}

    public static List<Entry> entries() {
        return ENTRIES;
    }

    public static List<Entry> entries(Section section, Tier tier) {
        return ENTRIES.stream().filter(e -> e.section() == section && e.tier() == tier).toList();
    }

    public static Entry get(Option option) {
        for (Entry entry : ENTRIES) {
            if (entry.option() == option) {
                return entry;
            }
        }
        throw new IllegalArgumentException("No config screen entry for option " + option.getName());
    }

    public static boolean replacedByLithium(Option option) {
        return option == FerriteConfig.THREADING_DETECTOR || option == FerriteConfig.REMOVE_BIOME_TEMPERATURE_CACHE;
    }
}
