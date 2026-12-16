package ferritealloy.mixin.structureblocks;

import ferritealloy.impl.StructureTemplateBlocks;
import ferritealloy.mixin.config.FerriteConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(StructureTemplate.class)
public class StructureTemplateMixin {
    @ModifyArg(
            method = "lambda$loadPalette$0",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate$StructureBlockInfo;<init>(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/nbt/CompoundTag;)V"
            ),
            index = 0
    )
    private static BlockPos ferritealloy$sharePosition(BlockPos pos) {
        return FerriteConfig.INTERN_STRUCTURE_POSITIONS.isEnabled()
                ? StructureTemplateBlocks.internPosition(pos)
                : StructureTemplateBlocks.sharePosition(pos);
    }

    @ModifyArg(
            method = "lambda$loadPalette$0",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;addToLists(Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate$StructureBlockInfo;Ljava/util/List;Ljava/util/List;Ljava/util/List;)V"
            ),
            index = 0
    )
    private static StructureTemplate.StructureBlockInfo ferritealloy$shareBlock(StructureTemplate.StructureBlockInfo info) {
        return FerriteConfig.INTERN_STRUCTURE_POSITIONS.isEnabled()
                ? StructureTemplateBlocks.internBlock(info)
                : StructureTemplateBlocks.share(info);
    }
}
