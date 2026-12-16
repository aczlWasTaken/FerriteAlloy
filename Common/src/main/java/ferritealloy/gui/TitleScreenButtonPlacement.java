package ferritealloy.gui;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.util.List;

public final class TitleScreenButtonPlacement {
    private static final String ACCESSIBILITY_KEY = "options.accessibility";
    private static final int GAP = 4;

    private TitleScreenButtonPlacement() {}

    public static int[] place(int screenWidth, int screenHeight, List<? extends GuiEventListener> children) {
        int size = FerriteAlloyButton.SIZE;
        int x;
        int y;
        AbstractWidget accessibility = findAccessibilityButton(children);
        if (accessibility != null) {
            x = accessibility.getRight() + GAP;
            y = accessibility.getY();
        } else {
            x = screenWidth / 2 + 104 + size + GAP;
            y = screenHeight / 4 + 48 + 2 * 24 + 36;
        }
        while (x + size <= screenWidth - 2) {
            if (isFree(x, y, size, children)) {
                return new int[]{x, y};
            }
            x += size + GAP;
        }
        return new int[]{GAP, GAP};
    }

    private static AbstractWidget findAccessibilityButton(List<? extends GuiEventListener> children) {
        for (GuiEventListener child : children) {
            if (child instanceof AbstractWidget widget
                    && widget.getMessage().getContents() instanceof TranslatableContents contents
                    && ACCESSIBILITY_KEY.equals(contents.getKey())) {
                return widget;
            }
        }
        return null;
    }

    private static boolean isFree(int x, int y, int size, List<? extends GuiEventListener> children) {
        for (GuiEventListener child : children) {
            if (child instanceof AbstractWidget w && w.isVisible()
                    && x < w.getRight() && w.getX() < x + size && y < w.getBottom() && w.getY() < y + size) {
                return false;
            }
        }
        return true;
    }
}
