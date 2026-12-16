package ferritealloy.mixin.templateevict;

import ferritealloy.impl.StructureTemplateEviction;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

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
}
