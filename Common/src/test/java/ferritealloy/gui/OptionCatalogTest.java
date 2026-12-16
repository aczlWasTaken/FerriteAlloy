package ferritealloy.gui;

import ferritealloy.gui.OptionCatalog.Entry;
import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteConfig.Option;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class OptionCatalogTest {
    @Test
    void everyOptionIsOnTheScreenExactlyOnce() {
        Set<Option> seen = new HashSet<>();
        for (Entry entry : OptionCatalog.entries()) {
            assertTrue(FerriteConfig.all().contains(entry.option()), entry.option().getName() + " is not a config option");
            assertTrue(seen.add(entry.option()), entry.option().getName() + " is listed twice");
        }
        for (Option option : FerriteConfig.all()) {
            assertTrue(seen.contains(option), option.getName() + " is missing from the config screen");
            assertSame(option, OptionCatalog.get(option).option());
        }
    }

    @Test
    void defaultsAndOptInsMatchTheirRiskLabels() {
        assertTrue(FerriteConfig.CLEAR_IDLE_DATA_FIXER_CACHES.getDefaultValue());
        assertEquals(OptionCatalog.Tier.CAUTIOUS, OptionCatalog.get(FerriteConfig.CLEAR_IDLE_DATA_FIXER_CACHES).tier());
        assertTrue(FerriteConfig.COMPACT_EMPTY_CHUNK_COLLECTIONS.getDefaultValue());
        assertEquals(OptionCatalog.Tier.SAFE, OptionCatalog.get(FerriteConfig.COMPACT_EMPTY_CHUNK_COLLECTIONS).tier());
        assertFalse(FerriteConfig.SHARE_BLOCKSTATE_CACHES.getDefaultValue());
        assertEquals(OptionCatalog.Tier.CAUTIOUS, OptionCatalog.get(FerriteConfig.SHARE_BLOCKSTATE_CACHES).tier());
        assertEquals(java.util.List.of(FerriteConfig.DEDUP_BLOCKSTATE_CACHE),
                FerriteConfig.SHARE_BLOCKSTATE_CACHES.getDependencies());
        assertFalse(FerriteConfig.INTERN_REPEATED_STRINGS.getDefaultValue());
        assertEquals(OptionCatalog.Tier.RISKY, OptionCatalog.get(FerriteConfig.INTERN_REPEATED_STRINGS).tier());
    }

    @Test
    void optionsThatNeedAWarningAreOffByDefault() {
        for (Entry entry : OptionCatalog.entries()) {
            if (entry.tier().needsWarning()) {
                assertFalse(entry.option().getDefaultValue(), entry.option().getName() + " must default to off");
            }
        }
    }

    @Test
    void namesAndRisksAreFilledInAndNamesAreUnique() {
        Set<String> names = new HashSet<>();
        for (Entry entry : OptionCatalog.entries()) {
            assertFalse(entry.name().isBlank(), entry.option().getName());
            assertFalse(entry.risk().isBlank(), entry.option().getName());
            assertTrue(names.add(entry.name()), "Duplicate name " + entry.name());
        }
    }

    @Test
    void upstreamOptionsAreInCoreAndAlloyOptionsInAlloy() {
        Set<Option> upstream = Set.of(FerriteConfig.NEIGHBOR_LOOKUP, FerriteConfig.PROPERTY_MAP,
                FerriteConfig.DEDUP_BLOCKSTATE_CACHE, FerriteConfig.DATACOMPONENTS, FerriteConfig.THREADING_DETECTOR,
                FerriteConfig.COMPACT_FAST_MAP);
        for (Entry entry : OptionCatalog.entries()) {
            OptionCatalog.Section expected = upstream.contains(entry.option())
                    ? OptionCatalog.Section.CORE : OptionCatalog.Section.ALLOY;
            assertEquals(expected, entry.section(), entry.option().getName());
        }
    }

    @Test
    void dependenciesAreNotInARiskierTierThanTheirDependents() {
        for (Entry entry : OptionCatalog.entries()) {
            for (Option dependency : entry.option().getDependencies()) {
                Entry dep = OptionCatalog.get(dependency);
                assertTrue(dep.tier().ordinal() >= entry.tier().ordinal(),
                        dependency.getName() + " is riskier than " + entry.option().getName());
            }
        }
    }
}
