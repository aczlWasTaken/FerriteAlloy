package ferritealloy.mixin.templateevict;

import ferritealloy.impl.StructureTemplateEviction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin {
    @Shadow
    public abstract StructureTemplateManager getStructureTemplateManager();

    @Inject(method = "tickServer", at = @At("TAIL"))
    private void ferritealloy$evictIdleTemplates(BooleanSupplier haveTime, CallbackInfo ci) {
        int now = StructureTemplateEviction.advanceClock();
        if ((Object) getStructureTemplateManager() instanceof StructureTemplateEviction.Holder holder) {
            holder.ferritealloy$tickEviction(now);
        }
    }
}
