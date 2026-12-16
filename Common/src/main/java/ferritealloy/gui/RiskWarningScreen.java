package ferritealloy.gui;

import ferritealloy.gui.OptionCatalog.Entry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.layouts.FrameLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.concurrent.TimeUnit;

public class RiskWarningScreen extends Screen {
    static final int WAIT_SECONDS = 5;

    private final Screen parent;
    private final Entry entry;
    private final Runnable onEnable;
    private final long openedAtNanos = System.nanoTime();
    private LinearLayout layout = LinearLayout.vertical().spacing(8);
    private @Nullable Button enableButton;

    public RiskWarningScreen(Screen parent, Entry entry, Runnable onEnable) {
        super(Component.literal("Turn on a " + entry.tier().title.toLowerCase(Locale.ROOT) + " option?"));
        this.parent = parent;
        this.entry = entry;
        this.onEnable = onEnable;
    }

    @Override
    protected void init() {
        ChatFormatting color = FerriteConfigScreen.tierColor(entry.tier());
        layout = LinearLayout.vertical().spacing(8);
        layout.defaultCellSetting().alignHorizontallyCenter();
        int textWidth = Math.min(this.width - 40, 340);

        layout.addChild(new StringWidget(Component.literal("⚠ ").append(this.title).append(" ⚠")
                .withStyle(color, ChatFormatting.BOLD), this.font));
        layout.addChild(new StringWidget(Component.literal(entry.name()).withStyle(ChatFormatting.WHITE), this.font));
        layout.addChild(new MultiLineTextWidget(Component.literal("What could go wrong:\n").withStyle(color)
                .append(Component.literal(entry.risk()).withStyle(ChatFormatting.WHITE)), this.font)
                .setMaxWidth(textWidth));
        layout.addChild(new MultiLineTextWidget(Component.literal("You can turn it off again in these settings at any"
                + " time. Changes apply after you restart Minecraft.").withStyle(ChatFormatting.GRAY), this.font)
                .setMaxWidth(textWidth).setCentered(true));

        LinearLayout buttons = LinearLayout.horizontal().spacing(8);
        buttons.addChild(Button.builder(Component.literal("Go back"), b -> this.onClose()).width(150).build());
        enableButton = buttons.addChild(Button.builder(Component.literal("Enable"), b -> {
            onEnable.run();
            this.minecraft.gui.setScreen(parent);
        }).width(150).build());
        layout.addChild(buttons);

        layout.visitWidgets(this::addRenderableWidget);
        updateEnableButton();
        this.repositionElements();
    }

    @Override
    protected void repositionElements() {
        layout.arrangeElements();
        FrameLayout.centerInRectangle(layout, this.getRectangle());
    }

    @Override
    public void tick() {
        updateEnableButton();
    }

    private void updateEnableButton() {
        if (enableButton == null) {
            return;
        }
        long waited = TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - openedAtNanos);
        long left = WAIT_SECONDS - waited;
        if (left > 0) {
            enableButton.active = false;
            enableButton.setMessage(Component.literal("Enable (" + left + ")"));
        } else {
            enableButton.active = true;
            enableButton.setMessage(Component.literal("Enable").withStyle(FerriteConfigScreen.tierColor(entry.tier())));
        }
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(parent);
    }
}
