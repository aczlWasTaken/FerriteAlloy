package ferritealloy.impl;

import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.lighting.DataLayerStorageMap;

import java.util.concurrent.atomic.LongAdder;

public final class UpdatedLightCollapse {
    private static final LongAdder COLLAPSED = new LongAdder();

    private UpdatedLightCollapse() {}

    public static void collapseChanged(LongSet changedSections, DataLayerStorageMap<?> updating) {
        boolean replaced = false;
        for (LongIterator it = changedSections.iterator(); it.hasNext(); ) {
            long section = it.nextLong();
            DataLayer layer = updating.getLayer(section);
            if (layer == null || layer.isDefinitelyHomogenous()) {
                continue;
            }
            int value = UniformLightLayers.uniformNonZeroValueUncounted(layer.getData());
            if (value > 0) {
                updating.setLayer(section, new DataLayer(value));
                replaced = true;
                COLLAPSED.increment();
            }
        }
        if (replaced) {
            updating.clearCache();
        }
    }

    public static long collapsed() {
        return COLLAPSED.sum();
    }
}
