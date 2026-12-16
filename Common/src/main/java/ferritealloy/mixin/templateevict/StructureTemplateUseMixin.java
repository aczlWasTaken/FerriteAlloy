package ferritealloy.mixin.templateevict;

import ferritealloy.impl.StructureTemplateEviction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(StructureTemplate.class)
public class StructureTemplateUseMixin implements StructureTemplateEviction.Tracked {
    @Unique
    private int ferritealloy$lastUse;
    @Unique
    private volatile boolean ferritealloy$pinned;

    @Override
    public int ferritealloy$lastUse() {
        return ferritealloy$lastUse;
    }

    @Override
    public void ferritealloy$setLastUse(int now) {
        ferritealloy$lastUse = now;
    }

    @Override
    public boolean ferritealloy$isPinned() {
        return ferritealloy$pinned;
    }

    @Override
    public void ferritealloy$pin() {
        ferritealloy$pinned = true;
    }

    @Inject(method = "fillFromWorld", at = @At("HEAD"))
    private void ferritealloy$pinOnFill(
            Level level, BlockPos origin, Vec3i size, boolean inludeEntities, List<Block> ignoreBlocks, CallbackInfo ci
    ) {
        StructureTemplateEviction.pin(this);
    }

    @Inject(method = "setAuthor", at = @At("HEAD"))
    private void ferritealloy$pinOnAuthor(String author, CallbackInfo ci) {
        StructureTemplateEviction.pin(this);
    }

    @Inject(
            method = "load(Lnet/minecraft/core/HolderGetter;Lnet/minecraft/nbt/CompoundTag;)V",
            at = @At("HEAD")
    )
    private void ferritealloy$pinOnReload(HolderGetter<Block> blockLookup, CompoundTag tag, CallbackInfo ci) {
        StructureTemplateEviction.onLoad(this);
    }
}
