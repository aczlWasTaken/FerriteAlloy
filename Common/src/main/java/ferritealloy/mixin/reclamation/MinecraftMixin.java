package ferritealloy.mixin.reclamation;

import ferritealloy.impl.MemoryReclamation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public class MinecraftMixin {
    @Inject(method = "<clinit>", at = @At("HEAD"))
    private static void ferritealloy$startReclamation(CallbackInfo ci) {
        MemoryReclamation.start();
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void ferritealloy$observeScreen(CallbackInfo ci) {
        Minecraft mc = (Minecraft) (Object) this;
        MemoryReclamation.screen(mc.level == null && mc.gui.screen() instanceof TitleScreen, mc.level != null);
    }
}
