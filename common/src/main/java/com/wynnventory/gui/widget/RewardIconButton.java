package com.wynnventory.gui.widget;

import com.wynntils.utils.MathUtils;
import com.wynntils.utils.colors.CommonColors;
import com.wynntils.utils.colors.CustomColor;
import com.wynntils.utils.render.RenderUtils;
import com.wynntils.utils.render.type.HorizontalAlignment;
import com.wynntils.utils.render.type.TextShadow;
import com.wynntils.utils.render.type.VerticalAlignment;
import com.wynnventory.gui.RewardIcon;
import com.wynnventory.model.item.simple.SimpleItem;
import com.wynnventory.model.item.simple.SimpleTierItem;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** A reward without a Wynntils guide item, drawn from its own texture. */
public class RewardIconButton extends WynnventoryButton {
    private final RewardIcon icon;
    private final SimpleItem item;

    public RewardIconButton(int x, int y, int width, int height, RewardIcon icon, SimpleItem item) {
        super(x, y, width, height, "");
        this.icon = icon;
        this.item = item;
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g) {
        RenderUtils.drawTexturedRect(
                g,
                icon.resource(),
                CustomColor.NONE,
                getX(),
                getY(),
                getWidth(),
                getHeight(),
                0,
                0,
                RewardIcon.SIZE,
                RewardIcon.SIZE,
                RewardIcon.SIZE,
                RewardIcon.SIZE);
        renderText(
                g,
                String.valueOf(item.getAmount()),
                CommonColors.WHITE,
                HorizontalAlignment.RIGHT,
                VerticalAlignment.BOTTOM,
                TextShadow.OUTLINE);
    }

    public List<FormattedCharSequence> getTooltipLines() {
        String name = item.getName();
        if (item instanceof SimpleTierItem tierItem && tierItem.getTier() > 0) {
            name += " " + MathUtils.toRoman(tierItem.getTier());
        }

        return List.of(Component.literal(name).getVisualOrderText());
    }

    @Override
    public void onPress(InputWithModifiers input) {
        // Reward icons are non-interactive
    }
}
