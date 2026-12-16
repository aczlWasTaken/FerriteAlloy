package ferritealloy.gui;

import ferritealloy.mixin.config.FerriteCoreCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;

public final class FerriteCoreNotice {
    private static boolean shown;

    private FerriteCoreNotice() {
    }

    public static void showOnce(Minecraft minecraft) {
        if (shown || !FerriteCoreCompat.isFerriteCoreLoaded()) {
            return;
        }
        shown = true;
        minecraft.getToastManager().addToast(SystemToast.multiline(minecraft,
                SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                Component.literal("FerriteCore is installed"),
                Component.literal("Installing it with FerriteAlloy is not recommended. FerriteAlloy switched"
                        + " FerriteCore's options off; remove FerriteCore.")));
    }
}
