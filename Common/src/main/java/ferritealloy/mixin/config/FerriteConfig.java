package ferritealloy.mixin.config;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public class FerriteConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger(FerriteConfig.class);

    public static final Option NEIGHBOR_LOOKUP;
    public static final Option PROPERTY_MAP;
    public static final Option DEDUP_BLOCKSTATE_CACHE;
    public static final Option COMPACT_FAST_MAP;
    public static final Option THREADING_DETECTOR;
    public static final Option DATACOMPONENTS;
    public static final Option MODEL_CUBE_DEDUP;
    public static final Option COMPACT_UNIFONT;
    public static final Option BAKED_QUAD_DEDUP;
    public static final Option COLLAPSE_UNIFORM_LIGHT;
    public static final Option COLLAPSE_UPDATED_LIGHT;
    public static final Option SHARE_SINGLE_VALUE_CONTAINERS;
    public static final Option SHARE_STRUCTURE_TEMPLATE_BLOCKS;
    public static final Option INTERN_STRUCTURE_POSITIONS;
    public static final Option LAZY_CODEC_COMPRESSORS;
    public static final Option INTERN_CLIMATE_PARAMETERS;
    public static final Option SHARE_OCCLUSION_FACES;
    public static final Option LAZY_DATA_FIXER_TYPES;
    public static final Option RELEASE_MIXIN_COPIES;
    public static final Option SHARE_SINGLEPLAYER_CHUNKS;
    public static final Option SHARE_SINGLEPLAYER_LIGHT;
    public static final Option SMALL_CHUNK_BUILD_BUFFERS;
    public static final Option REMOVE_BIOME_TEMPERATURE_CACHE;
    public static final Option COMPACT_IMPOSTER_CHUNKS;
    public static final Option SMALL_CHUNK_MESH_HEAPS;
    public static final Option COMPACT_EMPTY_CHUNK_COLLECTIONS;
    public static final Option INTERN_STRUCTURE_TEMPLATE_NBT;
    public static final Option CLEAR_IDLE_DATA_FIXER_CACHES;
    public static final Option EVICT_IDLE_STRUCTURE_TEMPLATES;
    public static final Option DROP_FINISHED_NOISE_CHUNKS;
    public static final Option DROP_NOISE_CHUNKS_AFTER_BIOMES;
    public static final Option LAZY_BLOCK_STATE_MODELS;
    public static final Option SHARE_LAZY_MODEL_IDS;
    public static final Option RELEASE_MIXIN_SOURCES;
    public static final Option RELEASE_SPRITE_PIXELS;
    public static final Option PURGE_NATIVE_MEMORY_AFTER_LOAD;
    public static final Option SHARE_BLOCKSTATE_CACHES;
    public static final Option INTERN_REPEATED_STRINGS;
    public static final Option AGGRESSIVE_MEMORY_RECLAMATION;
    public static final Option COMPACT_PENDING_TICKS;
    public static final Option REMOVE_MEMORY_RESERVE;

    private static List<Option> allOptions = List.of();
    private static final Map<String, String> DISABLED_BY_MOD = new HashMap<>();

    static {
        ConfigBuilder builder = new ConfigBuilder();
        NEIGHBOR_LOOKUP = builder.createOption("replaceNeighborLookup", "Replace the blockstate neighbor table");
        PROPERTY_MAP = builder.createOption(
                "replacePropertyMap",
                "Do not store the properties of a state explicitly and read them" +
                        "from the replace neighbor table instead. Requires " + NEIGHBOR_LOOKUP.getName() + " to be enabled",
                NEIGHBOR_LOOKUP
        );
        DEDUP_BLOCKSTATE_CACHE = builder.createOption(
                "blockstateCacheDeduplication",
                "Deduplicate cached data for blockstates, most importantly collision and render shapes"
        );
        DATACOMPONENTS = builder.createOption(
                "dataComponentPatch",
                "Save memory overhead from empty data component maps/patched"
        );
        MODEL_CUBE_DEDUP = builder.createOption(
                "modelCubeDeduplication",
                "Share the geometry (faces and vertices) of identical entity model cubes between models (client only)"
        );
        COMPACT_UNIFONT = builder.createOption(
                "compactUnifontGlyphs",
                "Store the ~136k unifont fallback-font glyphs in shared arrays instead of three objects per glyph" +
                        " (client only)"
        );
        BAKED_QUAD_DEDUP = builder.createOption(
                "bakedQuadDeduplication",
                "Share identical baked block and item model faces between models while they are baked (client only)"
        );
        COLLAPSE_UNIFORM_LIGHT = builder.createOption(
                "collapseUniformLight",
                "Drop the 2 KB array of light layers that have the same non-zero light level everywhere (for example" +
                        " sections fully lit by the sky) when they are loaded, received or copied"
        );
        COLLAPSE_UPDATED_LIGHT = builder.createOption(
                "collapseUpdatedLight",
                "Also drop the array of uniform light layers right after the light engine updates them (for example" +
                        " sky light computed for newly generated chunks)"
        );
        SHARE_SINGLE_VALUE_CONTAINERS = builder.createOption(
                "shareSingleValueContainers",
                "Share the palette and storage of chunk sections that hold a single block or biome (for example all" +
                        " air) between sections, instead of three small objects per section"
        );
        SHARE_STRUCTURE_TEMPLATE_BLOCKS = builder.createOption(
                "shareStructureTemplateBlocks",
                "Share equal blocks and block positions between loaded structure templates (villages, ruins, ...)"
        );
        INTERN_STRUCTURE_POSITIONS = builder.createOption(
                "internStructurePositions",
                "Share every structure template block position exactly, through a table indexed by position, instead" +
                        " of a fixed-size cache that overflows when many structure mods are installed. Requires " +
                        SHARE_STRUCTURE_TEMPLATE_BLOCKS.getName() + " to be enabled",
                SHARE_STRUCTURE_TEMPLATE_BLOCKS
        );
        LAZY_CODEC_COMPRESSORS = builder.createOption(
                "lazyCodecCompressors",
                "Don't give every data codec an empty cache map up front; create it the first time it is used"
        );
        INTERN_CLIMATE_PARAMETERS = builder.createOption(
                "internClimateParameters",
                "Share equal climate ranges in the biome source's parameter tree"
        );
        SHARE_OCCLUSION_FACES = builder.createOption(
                "shareOcclusionFaces",
                "Share the per-face occlusion shapes of block states that have the same occlusion shape (stairs, slabs," +
                        " walls, many modded blocks) instead of building them again for every state"
        );
        LAZY_DATA_FIXER_TYPES = builder.createOption(
                "lazyDataFixerTypes",
                "Only build the data fixer's type information when data saved by an older game version (old worlds," +
                        " older mod structures) actually needs upgrading, instead of at every start"
        );
        RELEASE_MIXIN_COPIES = builder.createOption(
                "releaseMixinCopies",
                "Let Mixin drop the copy of each mod's mixin code it made for the last class it changed, instead of" +
                        " keeping it for the whole session (matters with many mods)"
        );
        SHARE_SINGLEPLAYER_CHUNKS = builder.createOption(
                "shareSingleplayerChunks",
                "In singleplayer, let the game window use the built-in server's copy of each chunk's blocks and" +
                        " biomes instead of keeping a second, identical copy. Whichever side changes a chunk section" +
                        " first gets its own copy again"
        );
        SHARE_SINGLEPLAYER_LIGHT = builder.createOption(
                "shareSingleplayerLight",
                "In singleplayer, let the game window use the built-in server's copy of each chunk section's light" +
                        " data instead of keeping a second, identical copy. The window gets its own copy again" +
                        " before it changes the light of a section"
        );
        SMALL_CHUNK_BUILD_BUFFERS = builder.createOption(
                "smallChunkBuildBuffers",
                "Start the buffers each chunk-building thread keeps at 256 KB and let them grow when a chunk needs" +
                        " more, instead of reserving almost 9 MB per CPU thread up front (client only; Sodium" +
                        " builds chunks its own way, so this saves nothing with Sodium)"
        );
        REMOVE_BIOME_TEMPERATURE_CACHE = builder.createOption(
                "removeBiomeTemperatureCache",
                "Work out biome temperatures directly instead of keeping a cache of recent results for every biome on" +
                        " every world generation thread (same results). Disabled automatically when Lithium is" +
                        " installed, which does the same"
        );
        COMPACT_IMPOSTER_CHUNKS = builder.createOption(
                "compactImposterChunks",
                "Let the wrapper the server puts around each loaded chunk use that chunk's own sections and sky light" +
                        " data instead of allocating an empty set it never uses"
        );
        CLEAR_IDLE_DATA_FIXER_CACHES = builder.createOption(
                "clearIdleDataFixerCaches",
                "Empty the data fixer's caches once no old data (older mod structures, old worlds) has been" +
                        " upgraded for 30 seconds; the next upgrade computes what it needs again"
        );
        SMALL_CHUNK_MESH_HEAPS = builder.createOption(
                "smallChunkMeshHeaps",
                "Keep the chunk geometry sent to the graphics card in blocks of 36 MB (8 MB for the sorting data of" +
                        " water and glass) instead of 128 MB (32 MB), adding blocks as more chunks are drawn, instead" +
                        " of reserving about 400 MB of them when a world opens. Also applies with Sodium, which" +
                        " leaves vanilla's blocks allocated but unused (client only)"
        );
        COMPACT_EMPTY_CHUNK_COLLECTIONS = builder.createOption(
                "compactEmptyChunkCollections",
                "Start the lists each chunk keeps for scheduled block and fluid updates and game event listeners" +
                        " (and, in the game window, its block entities) at their smallest size instead of room for" +
                        " 16 entries. Almost all of them stay empty; they grow when a chunk needs more"
        );
        THREADING_DETECTOR = builder.createOption(
                "useSmallThreadingDetector",
                "Replace the objects used to detect multi-threaded access to chunk sections by a small lock token" +
                        " kept in vanilla's own field." +
                        " A mod that re-acquires a section it already holds gets an immediate, descriptive crash" +
                        " where vanilla would hang forever. Disabled automatically when Lithium is installed, which" +
                        " removes these objects itself (same memory saving)"
        );
        COMPACT_FAST_MAP = builder.createOptInOption(
                "compactFastMap",
                "Use a slightly more compact, but also slightly slower representation for block states"
        );
        INTERN_STRUCTURE_TEMPLATE_NBT = builder.createOptInOption(
                "internStructureTemplateNbt",
                "(Prototype) Share equal keys and unchangeable values (texts, numbers) in the block entity and entity" +
                        " data that loaded structure templates keep; every compound and list stays the template's own"
        );
        EVICT_IDLE_STRUCTURE_TEMPLATES = builder.createOptInOption(
                "evictIdleStructureTemplates",
                "(Prototype) Drop structure templates nothing has used for 5 minutes from the server's template cache;" +
                        " they are read from their file again when a structure needs them. Templates changed by a" +
                        " structure block are kept"
        );
        DROP_FINISHED_NOISE_CHUNKS = builder.createOptInOption(
                "dropFinishedNoiseChunks",
                "(Prototype) Let chunks that are still being generated forget their terrain noise caches once the" +
                        " carvers step is done (vanilla never uses them again); a mod that asks for them later gets" +
                        " them rebuilt"
        );
        DROP_NOISE_CHUNKS_AFTER_BIOMES = builder.createOptInOption(
                "dropNoiseChunksAfterBiomes",
                "(Prototype) Also free the terrain noise caches of chunks that are waiting at the outermost" +
                        " world generation ring (after the biomes step). The terrain step builds them a second time," +
                        " so every new chunk costs a little more CPU. Chunks that blend with old-world chunks keep" +
                        " theirs. Needs dropFinishedNoiseChunks",
                DROP_FINISHED_NOISE_CHUNKS
        );
        LAZY_BLOCK_STATE_MODELS = builder.createOptInOption(
                "lazyBlockStateModels",
                "(Prototype) Bake the model of a block state the first time the game needs it (a chunk containing" +
                        " it is drawn, a particle, ...) instead of baking every block state's model when resources" +
                        " load; models are kept once baked. Keeps the unbaked models in memory instead. Has no effect" +
                        " when MoreCulling is installed (client only)"
        );
        SHARE_LAZY_MODEL_IDS = builder.createOptInOption(
                "shareLazyModelIds",
                "(Prototype) Make equal model ids and rotations in the unbaked block state definitions that" +
                        " lazyBlockStateModels keeps share one instance (client only). Needs lazyBlockStateModels",
                LAZY_BLOCK_STATE_MODELS
        );
        RELEASE_MIXIN_SOURCES = builder.createOptInOption(
                "releaseMixinSources",
                "(Prototype) Let Mixin keep a small compressed copy of each mod's mixin code instead of the full one once" +
                        " that mixin has been applied to every class it targets; it is unpacked again if it is needed" +
                        " later"
        );
        RELEASE_SPRITE_PIXELS = builder.createOptInOption(
                "releaseSpritePixels",
                "(Prototype) Free the copy of each texture atlas sprite's pixels that the game keeps in native memory" +
                        " after uploading it to the graphics card (animated sprites keep theirs); a small map of its" +
                        " transparent pixels is kept instead. Has no effect when MoreCulling is installed (client only)"
        );
        PURGE_NATIVE_MEMORY_AFTER_LOAD = builder.createOptInOption(
                "purgeNativeMemoryAfterLoad",
                "(Prototype) When resources finish loading (at startup, F3+T, resource pack changes), make the" +
                        " native memory allocator (jemalloc) give the memory it no longer uses back to the system." +
                        " Needed for releaseSpritePixels to lower the game's memory use (client only)"
        );
        SHARE_BLOCKSTATE_CACHES = builder.createOptInOption(
                "shareBlockStateCaches",
                "(Prototype) Let block states with identical cached collision data share one cache object instead" +
                        " of each keeping its own. Requires " + DEDUP_BLOCKSTATE_CACHE.getName() + " to be enabled",
                DEDUP_BLOCKSTATE_CACHE
        );
        INTERN_REPEATED_STRINGS = builder.createOptInOption(
                "internRepeatedStrings",
                "(Prototype) Share equal texts the game keeps thousands of copies of: identifier namespaces," +
                        " advancement criterion names, and the script and region codes of the text library's" +
                        " locale tables"
        );
        AGGRESSIVE_MEMORY_RECLAMATION = builder.createOptInOption(
                "aggressiveMemoryReclamation",
                "(Prototype) Encourage ZGC or G1 to keep less spare memory. May increase CPU use and cause" +
                        " pauses. Does not lower the heap maximum or change launcher settings (client only)"
        );
        COMPACT_PENDING_TICKS = builder.createOptInOption(
                "compactPendingTicks",
                "(Prototype) Store the block and fluid updates a loaded chunk was saved with more compactly until the" +
                        " chunk starts ticking. Saves most at render distances far beyond the simulation distance"
        );
        REMOVE_MEMORY_RESERVE = builder.createOptInOption(
                "removeMemoryReserve",
                "(Dangerous) Don't allocate the 10 MB block of memory vanilla keeps spare to show the out-of-memory" +
                        " screen and save the world when the game runs out of memory. Saves about 10 MB, but an" +
                        " out-of-memory crash may then happen without saving"
        );
        builder.finish();
    }

    public static List<Option> all() {
        return allOptions;
    }

    public static @Nullable String disabledByMod(Option option) {
        return DISABLED_BY_MOD.get(option.getName());
    }

    public static class ConfigBuilder {
        private final List<Option> options = new ArrayList<>();

        public Option createOption(String name, String comment, Option... dependencies) {
            Option result = new Option(name, comment, true, dependencies);
            options.add(result);
            return result;
        }

        public Option createOptInOption(String name, String comment, Option... dependencies) {
            Option result = new Option(name, comment, false, dependencies);
            options.add(result);
            return result;
        }

        private void finish() {
            allOptions = List.copyOf(options);
            IPlatformConfigHooks platformHooks = IPlatformConfigHooks.loadHooks();
            try {
                platformHooks.readAndUpdateConfig(options);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }

            Set<String> optionNames = options.stream().map(FerriteConfig.Option::getName).collect(Collectors.toSet());
            Set<String> disabledOptions = new HashSet<>();
            platformHooks.collectDisabledOverrides((disabledOption, modId) -> {
                if (!optionNames.contains(disabledOption)) {
                    LOGGER.warn(
                            "Mod {} tried to disabled FerriteAlloy option {}, which does not exist",
                            modId,
                            disabledOption
                    );
                } else {
                    LOGGER.warn("Mod {} disabled FerriteAlloy option {}", modId, disabledOption);
                    disabledOptions.add(disabledOption);
                    DISABLED_BY_MOD.putIfAbsent(disabledOption, modId);
                }
            });
            applyDisabledOverrides(options, disabledOptions, DISABLED_BY_MOD);
        }
    }

    static void applyDisabledOverrides(List<Option> options, Set<String> disabledOptions,
                                       Map<String, String> disabledByMod) {
        for (Option option : options) {
            if (disabledOptions.contains(option.getName())) {
                option.set($ -> false);
                continue;
            }
            if (!option.isEnabled()) {
                continue;
            }
            for (Option dependency : option.getDependencies()) {
                if (!dependency.isEnabled()) {
                    String mod = disabledByMod.getOrDefault(dependency.getName(), "a mod");
                    LOGGER.warn("Turning off FerriteAlloy option {}: it needs {}, which {} turned off",
                            option.getName(), dependency.getName(), mod);
                    option.set($ -> false);
                    disabledByMod.putIfAbsent(option.getName(), mod);
                    break;
                }
            }
        }
    }

    public static class Option {
        private final String name;
        private final String comment;
        private final boolean defaultValue;
        private final List<Option> dependencies;
        @Nullable
        private Boolean value;

        public Option(String name, String comment, boolean defaultValue, Option... dependencies) {
            this.name = name;
            this.comment = comment;
            this.defaultValue = defaultValue;
            this.dependencies = Arrays.asList(dependencies);
        }

        public void set(Predicate<String> isEnabled) {
            boolean enabled = isEnabled.test(getName());
            for (Option dep : dependencies) {
                if (enabled && !dep.isEnabled()) {
                    LOGGER.warn("Turning off FerriteAlloy option {}: it needs {}, which is off in the config",
                            getName(), dep.getName());
                    enabled = false;
                }
            }
            this.value = enabled;
        }

        public String getName() {
            return name;
        }

        public String getComment() {
            return comment;
        }

        public boolean isEnabled() {
            return Objects.requireNonNull(value);
        }

        public boolean getDefaultValue() {
            return defaultValue;
        }

        public List<Option> getDependencies() {
            return dependencies;
        }
    }
}
