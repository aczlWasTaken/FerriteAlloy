package ferritealloy.mixin.lightsharing;

import ferritealloy.impl.SingleplayerLightSharing;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.lighting.DataLayerStorageMap;
import net.minecraft.world.level.lighting.LayerLightSectionStorage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LayerLightSectionStorage.class)
public class LayerLightSectionStorageMixin {
    @Shadow
    @Final
    protected DataLayerStorageMap<?> updatingSectionData;
    @Shadow
    @Final
    protected LongSet changedSections;

    @Inject(method = "setStoredLevel", at = @At("HEAD"))
    private void ferritealloy$copySharedBeforeSet(long blockPos, int level, CallbackInfo ci) {
        SingleplayerLightSharing.beforeWrite(updatingSectionData, changedSections, SectionPos.blockToSection(blockPos));
    }

    @Inject(method = "getDataLayerToWrite", at = @At("HEAD"))
    private void ferritealloy$copySharedBeforeWrite(long section, CallbackInfoReturnable<DataLayer> cir) {
        SingleplayerLightSharing.beforeWrite(updatingSectionData, changedSections, section);
    }
}
