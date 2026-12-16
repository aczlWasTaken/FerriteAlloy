package ferritealloy.gui;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;

public class FerriteAlloyButton extends Button {
    public static final int SIZE = 20;
    private static final Logger LOGGER = LoggerFactory.getLogger(FerriteAlloyButton.class);
    private static final Identifier ICON = Identifier.fromNamespaceAndPath("ferritealloy", "dynamic/settings_icon");
    private static final int ICON_SIZE = 16;
    private static final int ICON_TEXTURE_SIZE = 32;
    private static @Nullable Boolean iconLoaded;

    public FerriteAlloyButton(Screen parent) {
        super(0, 0, SIZE, SIZE, Component.literal("FerriteAlloy Settings"),
                b -> Minecraft.getInstance().gui.setScreen(new FerriteConfigScreen(parent)), DEFAULT_NARRATION);
        this.setTooltip(Tooltip.create(Component.literal("FerriteAlloy Settings")));
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics) {
        this.extractDefaultSprite(graphics);
        if (loadIcon()) {
            int offset = (SIZE - ICON_SIZE) / 2;
            graphics.blit(GuiPipeline.TEXTURED, ICON, this.getX() + offset, this.getY() + offset, 0, 0,
                    ICON_SIZE, ICON_SIZE, ICON_TEXTURE_SIZE, ICON_TEXTURE_SIZE, ICON_TEXTURE_SIZE, ICON_TEXTURE_SIZE,
                    ARGB.white(this.alpha));
        } else {
            this.extractScrollingStringOverContents(
                    graphics.textRendererForWidget(this, GuiGraphicsExtractor.HoveredTextEffects.NONE),
                    Component.literal("FA"), 2);
        }
    }

    private static boolean loadIcon() {
        if (iconLoaded == null) {
            iconLoaded = false;
            try (InputStream in = FerriteAlloyButton.class.getResourceAsStream("/assets/ferritealloy/icon.png")) {
                if (in == null) {
                    LOGGER.warn("FerriteAlloy's assets/ferritealloy/icon.png is missing from the mod jar");
                } else {
                    NativeImage logo = NativeImage.read(in);
                    NativeImage icon = downscale(logo, ICON_TEXTURE_SIZE);
                    logo.close();
                    TextureResources texture = TextureResources.from2dImage(() -> "FerriteAlloy settings icon", icon);
                    icon.close();
                    Minecraft.getInstance().getTextureManager()
                            .registerProvider(ICON, new ExternalTextureProvider(texture));
                    iconLoaded = true;
                }
            } catch (Exception e) {
                LOGGER.warn("Could not load FerriteAlloy's logo for the title screen button", e);
            }
        }
        return iconLoaded;
    }

    private static NativeImage downscale(NativeImage source, int size) {
        NativeImage result = new NativeImage(size, size, true);
        int blockW = Math.max(1, source.getWidth() / size);
        int blockH = Math.max(1, source.getHeight() / size);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                long a = 0, r = 0, g = 0, b = 0;
                int count = 0;
                for (int dy = 0; dy < blockH; dy++) {
                    for (int dx = 0; dx < blockW; dx++) {
                        int sx = Math.min(source.getWidth() - 1, x * blockW + dx);
                        int sy = Math.min(source.getHeight() - 1, y * blockH + dy);
                        int argb = source.getPixel(sx, sy);
                        int alpha = argb >>> 24;
                        a += alpha;
                        r += (long) ((argb >> 16) & 0xFF) * alpha;
                        g += (long) ((argb >> 8) & 0xFF) * alpha;
                        b += (long) (argb & 0xFF) * alpha;
                        count++;
                    }
                }
                int outA = (int) (a / count);
                int outR = a == 0 ? 0 : (int) (r / a);
                int outG = a == 0 ? 0 : (int) (g / a);
                int outB = a == 0 ? 0 : (int) (b / a);
                result.setPixel(x, y, outA << 24 | outR << 16 | outG << 8 | outB);
            }
        }
        return result;
    }
}
