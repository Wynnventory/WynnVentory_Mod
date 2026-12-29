package com.wynnventory.gui.widget;

import com.wynntils.core.text.StyledText;
import com.wynntils.utils.colors.CustomColor;
import com.wynntils.utils.render.FontRenderer;
import com.wynntils.utils.render.type.HorizontalAlignment;
import com.wynntils.utils.render.type.TextShadow;
import com.wynntils.utils.render.type.VerticalAlignment;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

public abstract class WynnventoryButton extends AbstractButton {
    protected String label;

    protected WynnventoryButton(int x, int y, int width, int height, String label) {
        super(x, y, width, height, Component.literal(label));
        this.label = label;
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor guiGraphics) {
        extractDefaultSprite(guiGraphics);
        extractDefaultLabel(guiGraphics.textRendererForWidget(this, GuiGraphicsExtractor.HoveredTextEffects.NONE));
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {}

    protected void renderText(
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

    protected String getLabel() {
        return this.label;
    }
}
