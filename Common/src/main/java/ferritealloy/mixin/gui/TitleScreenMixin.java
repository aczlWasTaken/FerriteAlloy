package ferritealloy.mixin.gui;

import ferritealloy.gui.FerriteCoreNotice;
import ferritealloy.gui.FerriteAlloyButton;
import ferritealloy.gui.TitleScreenButtonPlacement;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {
    protected TitleScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void ferritealloy$addSettingsButton(CallbackInfo ci) {
        int[] position = TitleScreenButtonPlacement.place(this.width, this.height, this.children());
        FerriteAlloyButton button = new FerriteAlloyButton(this);
        button.setPosition(position[0], position[1]);
        this.addRenderableWidget(button);
        FerriteCoreNotice.showOnce(this.minecraft);
    }
}
