package ferritealloy.mixin.templatenbt;

import ferritealloy.impl.StructureTemplateNbt;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(StructureTemplate.class)
public class StructureTemplateLoadMixin {
    @Inject(
            method = "loadFrom(Lnet/minecraft/core/HolderGetter;Lnet/minecraft/nbt/CompoundTag;)V",
            at = @At("HEAD")
    )
    private void ferritealloy$internNbt(HolderGetter<Block> blockLookup, CompoundTag tag, CallbackInfo ci) {
        StructureTemplateNbt.internTemplate(tag);
    }
}
