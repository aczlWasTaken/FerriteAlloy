package ferritealloy.mixin.lightupdates;

import ferritealloy.impl.UpdatedLightCollapse;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.world.level.lighting.DataLayerStorageMap;
import net.minecraft.world.level.lighting.LayerLightSectionStorage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LayerLightSectionStorage.class)
public abstract class LayerLightSectionStorageMixin<M extends DataLayerStorageMap<M>> {
    @Shadow
    @Final
    protected LongSet changedSections;
    @Shadow
    @Final
    protected M updatingSectionData;

    @Inject(method = "swapSectionMap", at = @At("HEAD"))
    private void ferritealloy$collapseUniformChangedLayers(CallbackInfo ci) {
        if (!this.changedSections.isEmpty()) {
            UpdatedLightCollapse.collapseChanged(this.changedSections, this.updatingSectionData);
        }
    }
}
