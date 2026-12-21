package com.wynnventory.gui.widget;

import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.platform.InputConstants;
import com.wynntils.core.components.Services;
import com.wynntils.core.text.StyledText;
import com.wynntils.screens.guides.GuideItemStack;
import com.wynntils.screens.guides.aspect.GuideAspectItemStack;
import com.wynntils.screens.guides.augment.GuideAmplifierItemStack;
import com.wynntils.screens.guides.augment.GuideAugmentItemStack;
import com.wynntils.screens.guides.charm.GuideCharmItemStack;
import com.wynntils.screens.guides.dungeonkey.GuideDungeonKeyItemStack;
import com.wynntils.screens.guides.emerald.GuideEmeraldItemStack;
import com.wynntils.screens.guides.gear.GuideGearItemStack;
import com.wynntils.screens.guides.powder.GuidePowderItemStack;
import com.wynntils.screens.guides.rune.GuideRuneItemStack;
import com.wynntils.screens.guides.tome.GuideTomeItemStack;
import com.wynntils.screens.guides.ward.GuideWardItemStack;
import com.wynntils.utils.MathUtils;
import com.wynntils.utils.colors.CommonColors;
import com.wynntils.utils.colors.CustomColor;
import com.wynntils.utils.mc.KeyboardUtils;
import com.wynntils.utils.render.FontRenderer;
import com.wynntils.utils.render.RenderUtils;
import com.wynntils.utils.render.Texture;
import com.wynntils.utils.render.type.HorizontalAlignment;
import com.wynntils.utils.render.type.TextShadow;
import com.wynntils.utils.render.type.VerticalAlignment;
import com.wynnventory.gui.screen.RewardScreen;
import com.wynnventory.model.item.simple.SimpleGearItem;
import com.wynnventory.model.item.simple.SimpleItem;
import com.wynnventory.model.item.simple.SimpleTierItem;
import com.wynnventory.util.HttpUtils;
import java.net.URI;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.MouseButtonEvent;

public class ItemButton<T extends GuideItemStack> extends WynnventoryButton {
    private final T itemStack;
    private final SimpleItem simpleItem;

    public ItemButton(int x, int y, int width, int height, T itemStack, SimpleItem simpleItem) {
        super(x, y, width, height, "");
        this.itemStack = itemStack;
        this.simpleItem = simpleItem;
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g) {
        // Colored highlight like Wynntils (scaled to our box)
        CustomColor color = getCustomColor();
        if (color != CustomColor.NONE) {
            float hlSize = 2f * width;
            float hlOffset = width / 2f;
            RenderUtils.drawSprite(
                    g, Texture.HIGHLIGHT_WYNN, color, getX() - hlOffset, getY() - hlOffset, hlSize, hlSize);
        }

        // Draw item (MC item icon anchored at button origin, scaled)
        g.pose().pushMatrix();
        g.pose().translate(getX(), getY());
        float scale = width / 16f;
        g.pose().scale(scale, scale);
        RenderUtils.renderItem(g, itemStack, 0, 0);
        g.pose().popMatrix();

        if (simpleItem instanceof SimpleTierItem
                || itemStack instanceof GuideEmeraldItemStack
                || itemStack instanceof GuideRuneItemStack
                || itemStack instanceof GuidePowderItemStack
                || itemStack instanceof GuideAmplifierItemStack
                || itemStack instanceof GuideDungeonKeyItemStack
                || itemStack instanceof GuideWardItemStack) {
            renderText(
                    g,
                    String.valueOf(simpleItem.getAmount()),
                    CommonColors.WHITE,
                    HorizontalAlignment.RIGHT,
                    VerticalAlignment.BOTTOM,
                    TextShadow.OUTLINE);
        }
        // Favorite icon overlay (placed relative to button size)
        if (Services.Favorites.isFavorite(itemStack)) {
            float favScale = width / 18f;
            RenderUtils.drawScalingTexturedRect(
                    g,
                    Texture.FAVORITE_ICON.identifier(),
                    getX() + (12 * favScale),
                    getY() - (4 * favScale),
                    (int) (9 * favScale),
                    (int) (9 * favScale),
                    Texture.FAVORITE_ICON.width(),
                    Texture.FAVORITE_ICON.height());
        }

        if (simpleItem instanceof SimpleGearItem simpleGearItem && simpleGearItem.isShiny()) {
            renderText(g, "⬡", CommonColors.WHITE, TextShadow.NORMAL);
        }

        switch (itemStack) {
            case GuidePowderItemStack powderStack ->
                renderText(g, MathUtils.toRoman(powderStack.getTier()), getCustomColor(), TextShadow.OUTLINE);
            case GuideAspectItemStack aspectStack ->
                renderText(
                        g,
                        aspectStack.getAspectInfo().classType().getName().substring(0, 2),
                        getCustomColor(),
                        TextShadow.OUTLINE);
            case GuideAmplifierItemStack amplifierItemStack ->
                renderText(g, MathUtils.toRoman(amplifierItemStack.getTier()), getCustomColor(), TextShadow.OUTLINE);
            default -> {
                // Nothing special to be rendered
            }
        }

        // Ugly approach to prevent price tooltip rendering behind RewardScreen assets
        Screen screen = Minecraft.getInstance().gui.screen();
        String screenTitle = screen == null ? "" : screen.getTitle().getString();
        if (this.isHovered() && !screenTitle.equals(RewardScreen.CONTAINER_TITLE)) {
            g.setTooltipForNextFrame(Minecraft.getInstance().font, itemStack, g.mouseX(), g.mouseY());
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (!KeyboardUtils.isKeyDown(InputConstants.KEY_LSHIFT)
                && !KeyboardUtils.isKeyDown(InputConstants.KEY_RSHIFT)) {
            return false;
        }

        String unformattedName =
                StyledText.fromComponent(itemStack.getHoverName()).getStringWithoutFormatting();
        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
            Blaze3D.openUri(URI.create("https://www.wynnventory.com/history/" + HttpUtils.encode(unformattedName)));
            return true;
        } else if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            Services.Favorites.toggleFavorite(unformattedName);
        }

        return true;
    }

    @Override
    public void onPress(InputWithModifiers inputWithModifiers) {
        // Item buttons are non-interactive
    }

    private CustomColor getCustomColor() {
        return switch (itemStack) {
            case GuideGearItemStack gear ->
                CustomColor.fromTextColor(gear.getGearInfo().tier().getTextColor());
            case GuideTomeItemStack tome ->
                CustomColor.fromTextColor(tome.getTomeInfo().tier().getTextColor());
            case GuideCharmItemStack charm ->
                CustomColor.fromTextColor(charm.getCharmInfo().tier().getTextColor());
            case GuideAspectItemStack aspect ->
                CustomColor.fromTextColor(aspect.getAspectInfo().gearTier().getTextColor());
            case GuidePowderItemStack powder ->
                CustomColor.fromTextColor(powder.getElement().getLightColor());
            case GuideAugmentItemStack augment ->
                CustomColor.fromTextColor(augment.getGearTier().getTextColor());
            case GuideWardItemStack ward -> ward.getWardType().getColor();
            default -> CustomColor.NONE;
        };
    }

    private void renderText(GuiGraphicsExtractor g, String text, CustomColor color, TextShadow shadow) {
        renderText(g, text, color, HorizontalAlignment.LEFT, VerticalAlignment.TOP, shadow);
    }

    private void renderText(
            GuiGraphicsExtractor g,
            String text,
            CustomColor color,
            HorizontalAlignment hAlign,
            VerticalAlignment vAlign,
            TextShadow shadow) {
        float scale = width / 16f;
        FontRenderer.getInstance()
                .renderAlignedTextInBox(
                        g,
                        StyledText.fromString(text),
                        getX(),
                        (float) getX() + getWidth(),
                        getY(),
                        (float) getY() + getHeight(),
                        0,
                        color,
                        hAlign,
                        vAlign,
                        shadow,
                        scale);
    }

    public T getItemStack() {
        return itemStack;
    }
}
