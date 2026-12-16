package ferritealloy.gui;

import ferritealloy.gui.OptionCatalog.Entry;
import ferritealloy.gui.OptionCatalog.Section;
import ferritealloy.gui.OptionCatalog.Tier;
import ferritealloy.mixin.config.ConfigFileIO;
import ferritealloy.mixin.config.FerriteConfig;
import ferritealloy.mixin.config.FerriteConfig.Option;
import ferritealloy.mixin.config.FerriteMixinConfig;
import ferritealloy.mixin.config.IPlatformConfigHooks;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractCycleButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.tabs.MenuTabBar;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.components.tabs.Tab;
import net.minecraft.client.gui.components.tabs.TabManager;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.layouts.FrameLayout;
import net.minecraft.client.gui.layouts.Layout;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Consumer;

public class FerriteConfigScreen extends Screen {
    private static final Logger LOGGER = LoggerFactory.getLogger(FerriteConfigScreen.class);
    private static final int FOOTER_HEIGHT = 46;
    private static final int ROW_WIDTH = 310;

    private static Section lastSection = Section.CORE;
    private static final EnumMap<Section, Tier> LAST_TIER = new EnumMap<>(Map.of(Section.CORE, Tier.SAFE, Section.ALLOY, Tier.SAFE));

    private final Screen parent;
    private final Path configFile;
    private final Map<Option, Boolean> pending = new LinkedHashMap<>();

    private final TabManager sectionTabs = new TabManager(w -> this.addRenderableWidget(w), w -> this.removeWidget(w),
            this::onSectionSelected, tab -> {});
    private final TabManager tierTabs = new TabManager(w -> this.addRenderableWidget(w), w -> this.removeWidget(w),
            this::onTierSelected, tab -> {});
    private final Map<Section, SectionTab> sectionTabByKey = new EnumMap<>(Section.class);
    private final Map<Tier, TierTab> tierTabByKey = new EnumMap<>(Tier.class);
    private final List<TierButton> tierButtons = new ArrayList<>();
    private @Nullable MenuTabBar sectionBar;
    private @Nullable MultiLineTextWidget tierDescription;
    private @Nullable OptionList list;
    private @Nullable StringWidget restartNotice;
    private final List<Button> footerButtons = new ArrayList<>();
    private boolean initializing;

    public FerriteConfigScreen(Screen parent) {
        super(Component.literal("FerriteAlloy Settings"));
        this.parent = parent;
        IPlatformConfigHooks hooks = IPlatformConfigHooks.loadHooks();
        this.configFile = hooks.configFile();
        Map<String, Boolean> saved;
        try {
            saved = ConfigFileIO.read(configFile);
        } catch (IOException e) {
            LOGGER.warn("Could not read {}, showing the values the game started with", configFile, e);
            saved = new HashMap<>();
            for (Option option : FerriteConfig.all()) {
                saved.put(option.getName(), option.isEnabled());
            }
        }
        for (Option option : FerriteConfig.all()) {
            pending.put(option, saved.getOrDefault(option.getName(), option.getDefaultValue()));
        }
        for (Section section : Section.values()) {
            sectionTabByKey.put(section, new SectionTab(section));
        }
        for (Tier tier : Tier.values()) {
            tierTabByKey.put(tier, new TierTab(tier));
        }
    }

    @Override
    protected void init() {
        initializing = true;
        sectionBar = MenuTabBar.builder(sectionTabs, this.width)
                .addTab(Component.literal(Section.CORE.title), sectionTabByKey.get(Section.CORE))
                .addTab(Component.literal(Section.ALLOY.title), sectionTabByKey.get(Section.ALLOY))
                .build();
        this.addRenderableWidget(sectionBar);

        tierButtons.clear();
        for (Tier tier : Tier.values()) {
            tierButtons.add(this.addRenderableWidget(new TierButton(tierTabs, tierTabByKey.get(tier))));
        }
        tierDescription = this.addRenderableWidget(new MultiLineTextWidget(Component.empty(), this.font).setCentered(true));
        list = this.addRenderableWidget(new OptionList(this.minecraft, this.width, 100, 0));
        restartNotice = this.addRenderableWidget(new StringWidget(Component.literal(
                "Restart Minecraft to apply your changes.").withStyle(ChatFormatting.YELLOW), this.font));

        footerButtons.clear();
        footerButtons.add(this.addRenderableWidget(Button.builder(Component.literal("Reset to Defaults"), b -> resetToDefaults())
                .width(100).tooltip(Tooltip.create(Component.literal("Set every option back to what FerriteAlloy turns on by"
                        + " default. Nothing is saved until you press Done."))).build()));
        footerButtons.add(this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> this.minecraft.gui.setScreen(parent))
                .width(100).build()));
        footerButtons.add(this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> this.onClose())
                .width(100).build()));

        sectionBar.selectTab(lastSection.ordinal(), false);
        tierTabs.setCurrentTab(tierTabByKey.get(LAST_TIER.get(lastSection)), false);
        initializing = false;
        this.repositionElements();
        refreshContent();
    }

    @Override
    protected void repositionElements() {
        if (sectionBar == null || list == null || tierDescription == null || restartNotice == null) {
            return;
        }
        sectionBar.arrangeElements(this.width);
        int top = sectionBar.getRectangle().bottom() + 4;

        int tabsWidth = Math.min(400, this.width) - 28;
        int tabWidth = tabsWidth / tierButtons.size();
        int x = (this.width - tabWidth * tierButtons.size()) / 2;
        for (TierButton button : tierButtons) {
            button.setRectangle(tabWidth, 20, x, top);
            x += tabWidth;
        }
        top += 20 + 5;

        tierDescription.setMaxWidth(Math.min(this.width - 20, 360));
        tierDescription.setPosition((this.width - tierDescription.getWidth()) / 2, top);
        int listTop = top + 2 * this.font.lineHeight + 6;

        int footerTop = this.height - FOOTER_HEIGHT;
        list.updateSizeAndPosition(this.width, Math.max(0, footerTop - listTop), listTop);

        restartNotice.setPosition((this.width - restartNotice.getWidth()) / 2, footerTop + 5);
        int buttonsWidth = footerButtons.size() * 100 + (footerButtons.size() - 1) * 8;
        int buttonX = (this.width - buttonsWidth) / 2;
        for (Button button : footerButtons) {
            button.setPosition(buttonX, this.height - 26);
            buttonX += 108;
        }
    }

    private void onSectionSelected(Tab tab) {
        if (tab instanceof SectionTab sectionTab) {
            lastSection = sectionTab.section;
            if (!initializing) {
                tierTabs.setCurrentTab(tierTabByKey.get(LAST_TIER.get(lastSection)), false);
                refreshContent();
            }
        }
    }

    private void onTierSelected(Tab tab) {
        if (tab instanceof TierTab tierTab) {
            LAST_TIER.put(lastSection, tierTab.tier);
            if (!initializing) {
                refreshContent();
            }
        }
    }

    private void refreshContent() {
        if (list == null || tierDescription == null || restartNotice == null) {
            return;
        }
        Tier tier = LAST_TIER.get(lastSection);
        for (TierButton button : tierButtons) {
            int count = OptionCatalog.entries(lastSection, button.tier()).size();
            button.setMessage(Component.literal(button.tier().title + " (" + count + ")")
                    .withStyle(tierColor(button.tier())));
        }
        tierDescription.setMessage(Component.literal(tier.description).withStyle(ChatFormatting.GRAY));
        tierDescription.setPosition((this.width - tierDescription.getWidth()) / 2, tierDescription.getY());

        List<Entry> entries = OptionCatalog.entries(lastSection, tier);
        List<OptionList.Row> rows = new ArrayList<>();
        if (entries.isEmpty()) {
            rows.add(new MessageRow(Component.literal("No " + tier.title.toLowerCase(Locale.ROOT) + " options here.")
                    .withStyle(ChatFormatting.GRAY)));
        } else {
            for (Entry entry : entries) {
                rows.add(new OptionRow(createButton(entry)));
            }
        }
        list.setRows(rows);
        updateRestartNotice();
    }

    private void updateRestartNotice() {
        if (restartNotice != null) {
            restartNotice.setVisible(needsRestart());
        }
    }

    private CycleButton<Boolean> createButton(Entry entry) {
        Option option = entry.option();
        String disabledBy = FerriteConfig.disabledByMod(option);
        Option missingDependency = missingDependency(option);
        boolean locked = disabledBy != null || missingDependency != null;
        boolean shown = !locked && pending.get(option);

        MutableComponent name = Component.literal(entry.name());
        if (entry.tier().needsWarning()) {
            name = Component.literal("⚠ ").withStyle(tierColor(entry.tier())).append(name.withStyle(ChatFormatting.WHITE));
        }
        if (pending.get(option) != option.isEnabled()) {
            name = name.append(Component.literal(" *").withStyle(ChatFormatting.YELLOW));
        }

        CycleButton<Boolean> button = CycleButton.onOffBuilder(shown)
                .withTooltip(value -> Tooltip.create(tooltip(entry, disabledBy, missingDependency)))
                .create(0, 0, ROW_WIDTH, 20, name, (b, value) -> onToggled(entry, b, value));
        button.active = !locked;
        return button;
    }

    private Component tooltip(Entry entry, @Nullable String disabledBy, @Nullable Option missingDependency) {
        Option option = entry.option();
        MutableComponent text = Component.literal(option.getComment());
        if (text.getString().startsWith("(Prototype) ")) {
            text = Component.literal(text.getString().substring("(Prototype) ".length()));
        }
        text.append("\n\n").append(Component.literal(entry.tier().title + ": ").withStyle(tierColor(entry.tier())))
                .append(Component.literal(entry.risk()).withStyle(ChatFormatting.GRAY));
        text.append(Component.literal("\n\nDefault: " + (option.getDefaultValue() ? "On" : "Off")).withStyle(ChatFormatting.GRAY));
        Option disabledDependency = disabledBy == null ? null : dependencyDisabledByMod(option);
        if (disabledDependency != null) {
            text.append(Component.literal("\nNeeds \"" + OptionCatalog.get(disabledDependency).name()
                    + "\", which the mod \"" + FerriteConfig.disabledByMod(disabledDependency)
                    + "\" turned off; this setting is ignored while that mod is installed.")
                    .withStyle(ChatFormatting.RED));
        } else if (disabledBy != null) {
            text.append(Component.literal("\nTurned off by the mod \"" + disabledBy + "\", which asks FerriteAlloy to;"
                    + " this setting is ignored while that mod is installed.").withStyle(ChatFormatting.RED));
        } else if (missingDependency != null) {
            text.append(Component.literal("\nNeeds \"" + OptionCatalog.get(missingDependency).name() + "\" to be on.")
                    .withStyle(ChatFormatting.RED));
        }
        if (OptionCatalog.replacedByLithium(option) && FerriteMixinConfig.hasLithium()) {
            text.append(Component.literal("\nLithium is installed and does this itself, so this option has no effect"
                    + " right now.").withStyle(ChatFormatting.AQUA));
        }
        if (pending.get(option) != option.isEnabled()) {
            text.append(Component.literal("\nChanged: applies after a restart.").withStyle(ChatFormatting.YELLOW));
        }
        return text;
    }

    private void onToggled(Entry entry, AbstractCycleButton<Boolean> button, boolean value) {
        Option option = entry.option();
        if (value && entry.tier().needsWarning()) {
            button.setValue(false);
            this.minecraft.gui.setScreen(new RiskWarningScreen(this, entry, () -> {
                setPending(option, true);
                refreshContent();
            }));
            return;
        }
        setPending(option, value);
        refreshContent();
    }

    private void setPending(Option option, boolean value) {
        pending.put(option, value);
        if (!value) {
            for (Option other : FerriteConfig.all()) {
                if (other.getDependencies().contains(option)) {
                    setPending(other, false);
                }
            }
        }
    }

    private @Nullable Option missingDependency(Option option) {
        for (Option dependency : option.getDependencies()) {
            if (!pending.get(dependency)) {
                return dependency;
            }
        }
        return null;
    }

    private static @Nullable Option dependencyDisabledByMod(Option option) {
        for (Option dependency : option.getDependencies()) {
            if (FerriteConfig.disabledByMod(dependency) != null) {
                return dependency;
            }
        }
        return null;
    }

    private void resetToDefaults() {
        for (Option option : FerriteConfig.all()) {
            pending.put(option, option.getDefaultValue());
        }
        refreshContent();
    }

    private boolean needsRestart() {
        for (Map.Entry<Option, Boolean> e : pending.entrySet()) {
            if (e.getValue() != e.getKey().isEnabled() && FerriteConfig.disabledByMod(e.getKey()) == null) {
                return true;
            }
        }
        return false;
    }

    private void save() {
        try {
            ConfigFileIO.write(configFile, FerriteConfig.all(), name -> {
                for (Map.Entry<Option, Boolean> e : pending.entrySet()) {
                    if (e.getKey().getName().equals(name)) {
                        return e.getValue();
                    }
                }
                throw new IllegalStateException("Unknown option " + name);
            });
        } catch (IOException e) {
            LOGGER.error("Could not save FerriteAlloy settings to {}", configFile, e);
            SystemToast.add(this.minecraft.gui.toastManager(), SystemToast.SystemToastId.PERIODIC_NOTIFICATION,
                    Component.literal("Settings not saved"), Component.literal("Can't write the config file"));
        }
    }

    @Override
    public void onClose() {
        save();
        this.minecraft.gui.setScreen(parent);
    }

    static ChatFormatting tierColor(Tier tier) {
        return switch (tier) {
            case DANGEROUS -> ChatFormatting.RED;
            case RISKY -> ChatFormatting.GOLD;
            case CAUTIOUS -> ChatFormatting.YELLOW;
            case SAFE -> ChatFormatting.GREEN;
        };
    }

    private record SectionTab(Section section) implements Tab {
        public Component getTabTitle() {
            return Component.literal(section.title);
        }

        @Override
        public Component getTabExtraNarration() {
            return Component.empty();
        }

        @Override
        public void visitChildren(Consumer<AbstractWidget> childrenConsumer) {
        }

        @Override
        public void doLayout(ScreenRectangle screenRectangle) {
        }

        @Override
        public Layout getLayout() {
            return EMPTY_LAYOUT;
        }
    }

    private record TierTab(Tier tier) implements Tab {
        public Component getTabTitle() {
            return Component.literal(tier.title);
        }

        @Override
        public Component getTabExtraNarration() {
            return Component.literal(tier.description);
        }

        @Override
        public void visitChildren(Consumer<AbstractWidget> childrenConsumer) {
        }

        @Override
        public void doLayout(ScreenRectangle screenRectangle) {
        }

        @Override
        public Layout getLayout() {
            return EMPTY_LAYOUT;
        }
    }

    private static final Layout EMPTY_LAYOUT = new FrameLayout();

    private static class TierButton extends MenuTabBar.MenuTabButton {
        private final TabManager manager;
        private final TierTab tab;

        TierButton(TabManager manager, TierTab tab) {
            super(manager, tab, 80, 20, tab.getTabTitle());
            this.manager = manager;
            this.tab = tab;
        }

        Tier tier() {
            return tab.tier();
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {
            manager.setCurrentTab(tab, true);
        }
    }

    private static class OptionList extends ContainerObjectSelectionList<OptionList.Row> {
        OptionList(Minecraft minecraft, int width, int height, int y) {
            super(minecraft, width, height, y, 24);
            this.centerListVertically = false;
        }

        void setRows(List<Row> rows) {
            double scroll = this.scrollAmount();
            this.clearEntries();
            for (Row row : rows) {
                this.addEntry(row);
            }
            this.setScrollAmount(scroll);
        }

        @Override
        public int getRowWidth() {
            return ROW_WIDTH;
        }

        abstract static class Row extends ContainerObjectSelectionList.Entry<Row> {
        }
    }

    private static class OptionRow extends OptionList.Row {
        private final CycleButton<Boolean> button;

        OptionRow(CycleButton<Boolean> button) {
            this.button = button;
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
            button.setPosition(this.getContentX(), this.getContentY());
            button.extractRenderState(graphics);
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of(button);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of(button);
        }
    }

    private class MessageRow extends OptionList.Row {
        private final StringWidget widget;

        MessageRow(Component text) {
            this.widget = new StringWidget(text, FerriteConfigScreen.this.font);
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
            widget.setPosition(this.getContentXMiddle() - widget.getWidth() / 2, this.getContentY() + 6);
            widget.extractRenderState(graphics);
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of(widget);
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of(widget);
        }
    }
}
