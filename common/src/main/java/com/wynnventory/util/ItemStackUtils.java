package com.wynnventory.util;

import com.wynntils.core.components.Models;
import com.wynntils.core.text.StyledText;
import com.wynntils.mc.extension.ItemStackExtension;
import com.wynntils.models.gear.type.GearTier;
import com.wynntils.models.items.WynnItem;
import com.wynntils.models.items.WynnItemData;
import com.wynntils.models.items.items.game.AmplifierItem;
import com.wynntils.models.items.items.game.AspectItem;
import com.wynntils.models.items.items.game.CharmItem;
import com.wynntils.models.items.items.game.DungeonKeyItem;
import com.wynntils.models.items.items.game.EmeraldItem;
import com.wynntils.models.items.items.game.EmeraldPouchItem;
import com.wynntils.models.items.items.game.GatheringToolItem;
import com.wynntils.models.items.items.game.GearItem;
import com.wynntils.models.items.items.game.IngredientItem;
import com.wynntils.models.items.items.game.InsulatorItem;
import com.wynntils.models.items.items.game.MaterialItem;
import com.wynntils.models.items.items.game.MountItem;
import com.wynntils.models.items.items.game.PowderItem;
import com.wynntils.models.items.items.game.RuneItem;
import com.wynntils.models.items.items.game.SimulatorItem;
import com.wynntils.models.items.items.game.TomeItem;
import com.wynntils.models.items.items.game.WardItem;
import com.wynntils.models.items.properties.GearTierItemProperty;
import com.wynntils.models.items.properties.NamedItemProperty;
import com.wynntils.models.trademarket.type.TradeMarketPriceInfo;
import com.wynntils.utils.mc.LoreUtils;
import com.wynnventory.core.WynnventoryMod;
import com.wynnventory.model.item.simple.SimpleGearItem;
import com.wynnventory.model.item.simple.SimpleItem;
import com.wynnventory.model.item.simple.SimpleTierItem;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.item.ItemStack;

public class ItemStackUtils {
    private static final Pattern PRICE_PATTERN =
            Pattern.compile("§f(?:󐀀)?(?:(?<amount>\\d+(?:,\\d+)*)\\s§7x(?:§f)?\\s*)?(?<price>\\d+(?:,\\d+)*)§7");

    private ItemStackUtils() {}

    public static SimpleItem toSimpleItem(ItemStack stack) {
        return toSimpleItem(ItemStackUtils.getWynnItem(stack));
    }

    public static SimpleItem toSimpleItem(WynnItem item) {
        return switch (item) {
            case AmplifierItem amplifierItem -> SimpleTierItem.from(amplifierItem);
            case AspectItem aspectItem -> SimpleItem.from(aspectItem);
            case CharmItem charmItem -> SimpleGearItem.from(charmItem);
            case DungeonKeyItem dungeonKeyItem -> SimpleItem.from(dungeonKeyItem);
            case EmeraldItem emeraldItem -> SimpleItem.from(emeraldItem);
            case EmeraldPouchItem emeraldPouchItem -> SimpleTierItem.from(emeraldPouchItem);
            case GearItem gearItem -> SimpleGearItem.from(gearItem);
            case GatheringToolItem gatheringToolItem -> SimpleItem.from(gatheringToolItem);
            case MountItem mountItem -> SimpleTierItem.from(mountItem);
            case IngredientItem ingredientItem -> SimpleTierItem.from(ingredientItem);
            case InsulatorItem insulatorItem -> SimpleItem.from(insulatorItem);
            case MaterialItem materialItem -> SimpleTierItem.from(materialItem);
            case PowderItem powderItem -> SimpleTierItem.from(powderItem);
            case RuneItem runeItem -> SimpleItem.from(runeItem);
            case SimulatorItem simulatorItem -> SimpleItem.from(simulatorItem);
            case TomeItem tomeItem -> SimpleItem.from(tomeItem);
            case WardItem wardItem -> SimpleItem.from(wardItem);
            case null, default -> null;
        };
    }

    public static StyledText getWynntilsOriginalName(ItemStack stack) {
        return ((ItemStackExtension) stack).getOriginalName();
    }

    public static String getWynntilsOriginalNameAsString(WynnItem item) {
        ItemStack stack = item.getData().get(WynnItemData.ITEMSTACK_KEY);
        String originalName = getWynntilsOriginalName(stack).getNormalized().getStringWithoutFormatting();
        return StringUtils.removeNonAsciiChars(originalName);
    }

    public static WynnItem getWynnItem(ItemStack stack) {
        Optional<WynnItem> optionalWynnItem = Models.Item.getWynnItem(stack);
        return optionalWynnItem.orElse(null);
    }

    public static Component getCleanItemNameComponent(ItemStack stack) {
        StyledText styledText = getWynntilsOriginalName(stack).getNormalized();
        String cleanName = StringUtils.removeNonAsciiChars(styledText.getStringWithoutFormatting());

        Style style = stack.getHoverName().getSiblings().stream()
                .filter(c -> FontDescription.DEFAULT.equals(c.getStyle().getFont()))
                .filter(c -> !StringUtils.removeNonAsciiChars(c.getString()).isBlank())
                .map(Component::getStyle)
                .findFirst()
                .orElse(stack.getHoverName().getStyle());

        return Component.literal(cleanName).withStyle(style);
    }

    public static String getWynnItemName(ItemStack stack) {
        String name = Models.Item.asWynnItemProperty(stack, NamedItemProperty.class)
                .map(NamedItemProperty::getName)
                .orElseGet(() -> {
                    StyledText originalName = getWynntilsOriginalName(stack);
                    return originalName == null
                            ? stack.getHoverName().getString()
                            : originalName.getNormalized().getStringWithoutFormatting();
                });

        return StringUtils.removeNonAsciiChars(name).trim();
    }

    public static Component getWynnItemNameComponent(ItemStack stack) {
        return Component.literal(getWynnItemName(stack)).withStyle(getWynnItemNameStyle(stack));
    }

    private static Style getWynnItemNameStyle(ItemStack stack) {
        return switch (getWynnItem(stack)) {
            case GearTierItemProperty gearTierItem ->
                Style.EMPTY.withColor(gearTierItem.getGearTier().getTextColor());
            case PowderItem powderItem ->
                Style.EMPTY.withColor(powderItem.getPowderProfile().element().getLightColor());
            case RuneItem runeItem ->
                Style.EMPTY.withColor(runeItem.getType().getColor().asInt());
            case EmeraldItem ignored -> Style.EMPTY.withColor(ChatFormatting.GREEN);
            case WardItem wardItem
            when wardItem.getType() != null ->
                Style.EMPTY.withColor(wardItem.getType().getColor().asInt());
            case null, default -> Style.EMPTY.withColor(ChatFormatting.WHITE);
        };
    }

    public static String getPowderName(PowderItem item) {
        return item.getPowderProfile().element().getName() + " Powder";
    }

    public static TradeMarketPriceInfo calculateItemPriceInfo(ItemStack stack) {
        List<StyledText> loreLines = LoreUtils.getLore(stack);

        for (StyledText styledTextParts : loreLines) {
            Matcher matcher = styledTextParts.getMatcher(PRICE_PATTERN);
            if (matcher.find()) {
                int price = Integer.parseInt(matcher.group("price").replace(",", ""));
                String amountStr = matcher.group("amount");
                int amount = amountStr == null ? 1 : Integer.parseInt(amountStr.replace(",", ""));
                return new TradeMarketPriceInfo(price, price, amount);
            }
        }

        WynnventoryMod.logWarn("Could not find price line for trademarket item: "
                + stack.getHoverName().getString());
        return TradeMarketPriceInfo.EMPTY;
    }

    public static String getAmplifierName(AmplifierItem item) {
        String name = getWynntilsOriginalNameAsString(item);
        String[] nameParts = name.split(" ");

        if (nameParts.length > 1) {
            return nameParts[0] + " " + nameParts[1];
        }

        return name;
    }

    public static String getHorseName(MountItem item) {
        if (item.getName().isBlank()) return "";
        return StringUtils.toCamelCase(item.getName());
    }

    public static TextColor getRarityColorByName(String rarity) {
        return Optional.ofNullable(GearTier.fromString(rarity))
                .map(GearTier::getTextColor)
                .orElse(TextColor.WHITE);
    }
}
