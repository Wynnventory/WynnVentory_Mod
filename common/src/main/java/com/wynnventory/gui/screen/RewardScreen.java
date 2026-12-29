package com.wynnventory.gui.screen;

import com.wynntils.core.components.Models;
import com.wynntils.models.activities.type.Dungeon;
import com.wynntils.models.gear.type.GearTier;
import com.wynntils.screens.guides.GuideItemStack;
import com.wynntils.screens.guides.aspect.GuideAspectItemStack;
import com.wynntils.screens.guides.augment.GuideAmplifierItemStack;
import com.wynntils.screens.guides.augment.GuideInsulatorItemStack;
import com.wynntils.screens.guides.augment.GuideSimulatorItemStack;
import com.wynntils.screens.guides.charm.GuideCharmItemStack;
import com.wynntils.screens.guides.dungeonkey.GuideDungeonKeyItemStack;
import com.wynntils.screens.guides.gear.GuideGearItemStack;
import com.wynntils.screens.guides.powder.GuidePowderItemStack;
import com.wynntils.screens.guides.rune.GuideRuneItemStack;
import com.wynntils.screens.guides.tome.GuideTomeItemStack;
import com.wynntils.screens.guides.ward.GuideWardItemStack;
import com.wynntils.utils.MathUtils;
import com.wynnventory.api.service.RewardService;
import com.wynnventory.core.WynnventoryMod;
import com.wynnventory.core.config.ModConfig;
import com.wynnventory.core.config.settings.RewardLayoutMode;
import com.wynnventory.core.config.settings.RewardScreenSettings;
import com.wynnventory.gui.RewardIcon;
import com.wynnventory.gui.Sprite;
import com.wynnventory.gui.widget.FilterButton;
import com.wynnventory.gui.widget.ImageButton;
import com.wynnventory.gui.widget.ImageWidget;
import com.wynnventory.gui.widget.ItemButton;
import com.wynnventory.gui.widget.RectWidget;
import com.wynnventory.gui.widget.RewardIconButton;
import com.wynnventory.gui.widget.TextWidget;
import com.wynnventory.gui.widget.WynnventoryButton;
import com.wynnventory.model.item.simple.SimpleItem;
import com.wynnventory.model.item.simple.SimpleItemType;
import com.wynnventory.model.item.simple.SimpleTierItem;
import com.wynnventory.model.reward.RewardPool;
import com.wynnventory.model.reward.RewardType;
import com.wynnventory.util.ChatUtils;
import com.wynnventory.util.ItemStackUtils;
import java.io.IOException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class RewardScreen extends Screen {
    private final Screen parent;
    public static final String CONTAINER_TITLE = "Reward Screen";

    private static RewardType activeType = RewardType.LOOTRUN;
    private static final Map<String, GuideItemStack> wynnItemsByName = new HashMap<>();

    private final List<WynnventoryButton> itemWidgets = new ArrayList<>();
    private final List<WynnventoryButton> compactClippedWidgets = new ArrayList<>();
    private int compactHeaderHeight = 12;

    private int scrollIndex = 0;

    // Global scaling derived from tallest pool to fit vertically
    private double globalPoolScale = 1.0;
    private double tallestNaturalHeight = 0.0;
    private boolean scaleReady = false;

    // Recalc control to avoid repeated heavy work during drag-resize
    private boolean recalculating = false;
    private boolean pendingRecalc = false;
    private boolean suppressInitRecalc = false;
    private long lastResizeTime = 0;
    private static final long RESIZE_DEBOUNCE_MS = 250;

    // Screen layout
    private static final int MARGIN_Y = 40;
    private static final int MARGIN_X = 55;
    private static final int BOTTOM_PADDING = 20;
    private static final int ROW_SPACING_Y = 15;
    private static final int POOL_SPACING_X = 8;

    // Tab buttons (Lootrun / Raid)
    private static final int TAB_BUTTON_WIDTH = 100;
    private static final int TAB_BUTTON_HEIGHT = 20;
    private static final int TAB_BUTTON_SPACING = 10;

    // Settings & Reload buttons
    private static final int IMAGE_BUTTON_WIDTH = 20;
    private static final int IMAGE_BUTTON_HEIGHT = 20;
    private static final int IMAGE_BUTTON_PADDING_X = 15;

    // Carousel buttons
    private static final int NAV_BUTTON_WIDTH = 20;
    private static final int NAV_BUTTON_HEIGHT = 20;
    private static final int NAV_BUTTON_Y = 40;
    private static final int NAV_BUTTON_MARGIN = 20;

    // Sidebar
    private static final int SIDEBAR_WIDTH = 115;
    private static final int COMPACT_SIDEBAR_WIDTH = 30;
    private static final int SIDEBAR_Y = NAV_BUTTON_Y;

    // Layout constants for pools
    private static final int ITEMS_PER_ROW = 9;
    private static final int BASE_ITEM_SIZE = 16;
    private static final int BASE_PITCH = 18;
    private static final int INTERIOR_BODY_WIDTH = 176;
    private static final double TOP_AWNING_OVERLAP = 0.5; // Sections start halfway into pool top
    // Raid item types shown in the "Gear" section, and all types with a dedicated section; the rest is "Misc"
    private static final Set<SimpleItemType> GEAR_SECTION_TYPES = EnumSet.of(SimpleItemType.GEAR, SimpleItemType.CHARM);
    private static final Set<SimpleItemType> SECTIONED_RAID_TYPES =
            EnumSet.of(SimpleItemType.ASPECT, SimpleItemType.TOME, SimpleItemType.CHARM, SimpleItemType.GEAR);

    // Compact layout constants
    private static final int COMPACT_ITEM_SIZE = 14;
    private static final int COMPACT_ITEM_PITCH = 16;
    private static final int COMPACT_COL_MIN_WIDTH = 70;
    private static final int COMPACT_SECTION_HEADER_HEIGHT = 12;
    private static final float COMPACT_HEADER_LABEL_SCALE = 0.85f;
    private static final int COMPACT_COL_SPACING = 4;
    private static final float COMPACT_SECTION_LABEL_SCALE = 0.7f;
    private static final int COMPACT_LEFT_MARGIN = 10;

    // Compact scroll state (per-column vertical offsets)
    private final Map<RewardPool, Integer> compactScrollOffsets = new EnumMap<>(RewardPool.class);
    // Tracks content height per column for scroll clamping
    private final Map<RewardPool, Integer> compactContentHeights = new EnumMap<>(RewardPool.class);
    // Cached column layout for scroll hit-testing
    private int compactStartX;
    private int compactColWidth;
    private List<RewardPool> compactPools = List.of();

    public RewardScreen(Component title, Screen parent) {
        super(title);
        this.parent = parent;
    }

    public static void open() {
        Minecraft mc = Minecraft.getInstance();
        mc.gui.setScreen(new RewardScreen(Component.literal(CONTAINER_TITLE), mc.gui.screen()));
    }

    private boolean isCompactMode() {
        return ModConfig.getInstance().getRewardScreenSettings().getLayoutMode() == RewardLayoutMode.COMPACT;
    }

    private void triggerRecalc() {
        if (this.suppressInitRecalc) return;
        this.scaleReady = false;
        if (!this.recalculating) {
            recalcScaleAsync();
        } else {
            this.pendingRecalc = true;
        }
    }

    @Override
    protected void init() {
        itemWidgets.clear();
        compactClippedWidgets.clear();
        // During live window resizing, skip heavy widget rebuilds entirely.
        // We'll rebuild once after the resize settles via triggerRecalc() in resize().
        if (this.suppressInitRecalc) {
            return;
        }

        RewardScreenSettings s = ModConfig.getInstance().getRewardScreenSettings();

        if (wynnItemsByName.isEmpty()) {
            loadGuideItems();
        }

        int startX = (this.width - (TAB_BUTTON_WIDTH * 2 + TAB_BUTTON_SPACING)) / 2;
        int startY = 10;

        // Tab button (Lootrun)
        Button lootrunButton = Button.builder(Component.translatable("gui.wynnventory.reward.lootrun"), button -> {
                    activeType = RewardType.LOOTRUN;
                    this.scrollIndex = 0;
                    this.compactScrollOffsets.clear();
                    this.triggerRecalc();
                })
                .bounds(startX, startY, TAB_BUTTON_WIDTH, TAB_BUTTON_HEIGHT)
                .build();
        lootrunButton.active = (activeType != RewardType.LOOTRUN);
        this.addRenderableWidget(lootrunButton);

        // Tab button (Raid)
        Button raidButton = Button.builder(Component.translatable("gui.wynnventory.reward.raid"), button -> {
                    activeType = RewardType.RAID;
                    this.scrollIndex = 0;
                    this.compactScrollOffsets.clear();
                    this.triggerRecalc();
                })
                .bounds(startX + TAB_BUTTON_WIDTH + TAB_BUTTON_SPACING, startY, TAB_BUTTON_WIDTH, TAB_BUTTON_HEIGHT)
                .build();
        raidButton.active = (activeType != RewardType.RAID);
        this.addRenderableWidget(raidButton);

        // Settings Button
        this.addRenderableWidget(new ImageButton(
                this.width - IMAGE_BUTTON_WIDTH - 10,
                startY,
                IMAGE_BUTTON_WIDTH,
                IMAGE_BUTTON_HEIGHT,
                Sprite.SETTINGS_BUTTON,
                b -> SettingsScreen.open(this),
                Component.translatable("gui.wynnventory.reward.button.config")));

        // Reload Button
        this.addRenderableWidget(new ImageButton(
                this.width - (IMAGE_BUTTON_WIDTH * 2) - IMAGE_BUTTON_PADDING_X,
                startY,
                IMAGE_BUTTON_WIDTH,
                IMAGE_BUTTON_HEIGHT,
                Sprite.RELOAD_BUTTON,
                b -> RewardService.INSTANCE.reloadAllPools().thenRun(() -> {
                    this.triggerRecalc();
                    this.minecraft.execute(this::rebuildWidgets);
                }),
                Component.translatable("gui.wynnventory.reward.button.reload")));

        // Carousel nav arrows (only in default mode, and only when pools exceed page
        // capacity)
        if (!isCompactMode()) {
            int maxPerPage = Math.min(s.getMaxPoolsPerPage(), 2 * getCurrentColumns());
            if (getActivePools().size() > maxPerPage) {
                int middleY = (this.height - NAV_BUTTON_HEIGHT) / 2;
                ImageButton prevButton = new ImageButton(
                        NAV_BUTTON_MARGIN,
                        middleY,
                        NAV_BUTTON_WIDTH * 2,
                        NAV_BUTTON_HEIGHT * 2,
                        Sprite.ARROW_LEFT,
                        button -> scrollLeft(),
                        null);
                this.addRenderableWidget(prevButton);

                ImageButton nextButton = new ImageButton(
                        this.width - 130 - NAV_BUTTON_MARGIN,
                        middleY,
                        NAV_BUTTON_WIDTH * 2,
                        NAV_BUTTON_HEIGHT * 2,
                        Sprite.ARROW_RIGHT,
                        button -> scrollRight(),
                        null);
                this.addRenderableWidget(nextButton);
            }
        }

        // === SIDEBAR ===
        record FilterItem(String label, Sprite icon, BooleanSupplier getter, Consumer<Boolean> setter) {}
        List<FilterItem> filterItems = List.of(
                new FilterItem("Mythic", Sprite.MYTHIC_ICON, s::isShowMythic, s::setShowMythic),
                new FilterItem("Fabled", Sprite.FABLED_ICON, s::isShowFabled, s::setShowFabled),
                new FilterItem("Legendary", Sprite.LEGENDARY_ICON, s::isShowLegendary, s::setShowLegendary),
                new FilterItem("Rare", Sprite.RARE_ICON, s::isShowRare, s::setShowRare),
                new FilterItem("Unique", Sprite.UNIQUE_ICON, s::isShowUnique, s::setShowUnique),
                new FilterItem("Common", Sprite.COMMON_ICON, s::isShowCommon, s::setShowCommon),
                new FilterItem("Set", Sprite.SET_ICON, s::isShowSet, s::setShowSet));

        if (isCompactMode()) {
            // Narrow vertical filter bar
            int compactSidebarX = this.width - COMPACT_SIDEBAR_WIDTH - 10;
            int filterY = SIDEBAR_Y;

            // "Filters" label (slightly scaled down)
            Component filterTitle = Component.literal("Filters");
            float filterScale = 0.75f;
            int textW = (int) (this.font.width(filterTitle) * filterScale);
            int textX = compactSidebarX + (COMPACT_SIDEBAR_WIDTH - textW) / 2;
            this.addRenderableWidget(new TextWidget(textX, filterY, filterTitle, 0xFFFFFFFF, filterScale));

            // Vertically stacked filter icons
            int buttonSize = 16;
            int buttonSpacing = 18;
            int buttonX = compactSidebarX + (COMPACT_SIDEBAR_WIDTH - buttonSize) / 2;
            int buttonStartY = filterY + 12;

            for (int i = 0; i < filterItems.size(); i++) {
                FilterItem item = filterItems.get(i);
                addFilterButton(
                        item.label,
                        item.icon,
                        item.getter,
                        item.setter,
                        buttonX,
                        buttonStartY + i * buttonSpacing,
                        buttonSize);
            }
        } else {
            // Full-width sidebar with grid layout
            int sidebarX = this.width - SIDEBAR_WIDTH - 10;
            int filterY = SIDEBAR_Y;

            // Filter background texture
            this.addRenderableWidget(new ImageWidget(
                    sidebarX + 5,
                    filterY,
                    Sprite.FILTER_SECTION.width(),
                    Sprite.FILTER_SECTION.height(),
                    Sprite.FILTER_SECTION));

            Component filterTitle = Component.literal("Filters");
            int textW = this.font.width(filterTitle);
            int textX = (sidebarX + 7) + (Sprite.FILTER_SECTION.width() - textW) / 2;
            int textY = filterY + 3;
            this.addRenderableWidget(new TextWidget(textX, textY, filterTitle));

            int filterStartX = sidebarX + 9;
            int filterStartY = filterY + 18;
            int filterSpacingX = 20;
            int filterSpacingY = 20;
            int buttonsPerRow = 5;

            for (int i = 0; i < filterItems.size(); i++) {
                FilterItem item = filterItems.get(i);
                int row = i / buttonsPerRow;
                int col = i % buttonsPerRow;
                addFilterButton(
                        item.label,
                        item.icon,
                        item.getter,
                        item.setter,
                        filterStartX + col * filterSpacingX,
                        filterStartY + row * filterSpacingY,
                        16);
            }
        }

        // Populate the layout based on mode
        if (isCompactMode()) {
            populateCompactLayout();
        } else if (!this.scaleReady) {
            // Trigger scale calculation on first open; during window resize it's managed in
            // resize()
            this.triggerRecalc();
        } else {
            populateItemWidgets();
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        int mouseX = graphics.mouseX();
        int mouseY = graphics.mouseY();

        // Render compact column content with scissor clipping
        if (isCompactMode() && !compactClippedWidgets.isEmpty()) {
            int clipTop = MARGIN_Y + compactHeaderHeight;
            int clipBottom = this.height - BOTTOM_PADDING;
            graphics.enableScissor(0, clipTop, this.width, clipBottom);
            for (WynnventoryButton widget : compactClippedWidgets) {
                widget.extractRenderState(graphics);
            }
            graphics.disableScissor();
        }

        for (WynnventoryButton widget : itemWidgets) {
            if (widget.isHovered()) {
                // In compact mode, suppress tooltips outside the clipped region
                if (isCompactMode()) {
                    int clipTop = MARGIN_Y + compactHeaderHeight;
                    int clipBottom = this.height - BOTTOM_PADDING;
                    if (mouseY < clipTop || mouseY >= clipBottom) continue;
                }
                if (widget instanceof ItemButton<?> itemButton) {
                    graphics.setTooltipForNextFrame(this.font, itemButton.getItemStack(), mouseX, mouseY);
                } else if (widget instanceof RewardIconButton iconButton) {
                    graphics.setTooltipForNextFrame(iconButton.getTooltipLines(), mouseX, mouseY);
                }
            }
        }
    }

    @Override
    public void resize(int width, int height) {
        // Use native resize to manage recalculation once per resize cycle.
        // Suppress init-triggered recalc during this call to avoid duplicates.
        this.suppressInitRecalc = true;
        super.resize(width, height);
        this.suppressInitRecalc = false;

        this.lastResizeTime = System.currentTimeMillis();
    }

    @Override
    public void tick() {
        super.tick();
        if (this.lastResizeTime > 0 && System.currentTimeMillis() - this.lastResizeTime > RESIZE_DEBOUNCE_MS) {
            this.lastResizeTime = 0;
            this.triggerRecalc();
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amountX, double amountY) {
        if (isCompactMode()) {
            return handleCompactScroll(mouseX, amountY);
        }
        int maxPerPage = Math.min(
                ModConfig.getInstance().getRewardScreenSettings().getMaxPoolsPerPage(), 2 * getCurrentColumns());
        if (getActivePools().size() <= maxPerPage) {
            return false;
        }

        if (amountY > 0) {
            scrollLeft();
        } else if (amountY < 0) {
            scrollRight();
        }
        return true;
    }

    private void scrollLeft() {
        List<RewardPool> activePools = getActivePools();
        if (activePools.isEmpty()) return;
        scrollIndex--;
        if (scrollIndex < 0) {
            scrollIndex = activePools.size() - 1;
        }
        this.rebuildWidgets();
    }

    private void scrollRight() {
        List<RewardPool> activePools = getActivePools();
        if (activePools.isEmpty()) return;
        scrollIndex++;
        if (scrollIndex >= activePools.size()) {
            scrollIndex = 0;
        }
        this.rebuildWidgets();
    }

    @Override
    protected void rebuildWidgets() {
        super.rebuildWidgets();
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.parent);
    }

    private void loadGuideItems() {
        addStacks(
                Models.Gear.getAllGearInfos().map(GuideGearItemStack::new).toList(),
                s -> s.getGearInfo().name());
        addStacks(
                Models.Rewards.getAllTomeInfos().map(GuideTomeItemStack::new).toList(),
                s -> s.getTomeInfo().name());
        addStacks(
                Models.Rewards.getAllCharmInfos().map(GuideCharmItemStack::new).toList(),
                s -> s.getCharmInfo().name());
        addStacks(
                Models.Aspect.getAllAspectInfos()
                        .map(info -> new GuideAspectItemStack(info, 1))
                        .toList(),
                s -> s.getAspectInfo().name());
        addStacks(
                Models.Element.getAllPowderTierInfo().stream()
                        .map(GuidePowderItemStack::new)
                        .toList(),
                s -> s.getElement().getName() + " Powder " + s.getTier());
        addStacks(
                (Models.Rewards.getAllAmplifierInfo().stream()
                        .map(GuideAmplifierItemStack::new)
                        .toList()),
                s -> s.getHoverName().getString());
        addStacks(
                (Models.Rewards.getAllRuneInfo().stream()
                        .map(GuideRuneItemStack::new)
                        .toList()),
                RewardScreen::getOriginalName);
        addStacks(
                (Models.Rewards.getAllWardInfo().stream()
                        .map(GuideWardItemStack::new)
                        .toList()),
                RewardScreen::getOriginalName);

        addStacks(Models.Emerald.getAllEmeraldItems(), s -> s.getHoverName().getString());

        addStacks(getDungeonKeyItemStacks(), RewardScreen::getOriginalName);

        GuideInsulatorItemStack insulatorItemStack = new GuideInsulatorItemStack();
        wynnItemsByName.put(insulatorItemStack.getHoverName().getString(), insulatorItemStack);

        GuideSimulatorItemStack simulatorItemStack = new GuideSimulatorItemStack();
        wynnItemsByName.put(simulatorItemStack.getHoverName().getString(), simulatorItemStack);
    }

    private <T extends GuideItemStack> void addStacks(List<T> items, Function<T, String> nameMapper) {
        for (T item : items) {
            wynnItemsByName.computeIfAbsent(nameMapper.apply(item), k -> item);
        }
    }

    /**
     * The Wynn name a guide stack was built with. Potion-backed stacks (runes, wards, keys) carry no custom name,
     * so their hover name is the vanilla item's; the original name is what the crowdsourced items are keyed by.
     */
    private static String getOriginalName(GuideItemStack stack) {
        return ItemStackUtils.getWynntilsOriginalName(stack).getStringWithoutFormatting();
    }

    private void populateItemWidgets() {
        if (!scaleReady) return; // wait until we know the global scale from tallest pool

        int contentWidth = getContentWidth();
        List<RewardPool> allActivePools = getActivePools();
        if (allActivePools.isEmpty()) return;

        int currentColumns = getCurrentColumns();
        int maxPerPage =
                Math.min(ModConfig.getInstance().getRewardScreenSettings().getMaxPoolsPerPage(), 2 * currentColumns);
        int displayCount = Math.min(maxPerPage, allActivePools.size());
        int rows = (displayCount <= currentColumns) ? 1 : 2;
        int totalSpacing = POOL_SPACING_X * (currentColumns - 1);
        int sectionWidth = (contentWidth - totalSpacing) / currentColumns;

        int firstRowPools = Math.min(displayCount, currentColumns);
        int firstRowWidth = firstRowPools * sectionWidth + (firstRowPools - 1) * POOL_SPACING_X;
        int rowCenteringOffset = (contentWidth - firstRowWidth) / 2;

        for (int i = 0; i < displayCount; i++) {
            int row = i / currentColumns;
            int col = i % currentColumns;

            int poolIndex = (scrollIndex + i) % allActivePools.size();
            RewardPool pool = allActivePools.get(poolIndex);

            int currentX = MARGIN_X + rowCenteringOffset + (col * (sectionWidth + POOL_SPACING_X));

            double poolScale = this.globalPoolScale;
            int headerH = (int) (Sprite.LOOTRUN_POOL_TOP_SECTION.height() * poolScale);

            // Row Y starts at MARGIN_Y + row * (availableSpacePerRow + spacing)
            int headerW_ = Sprite.LOOTRUN_POOL_TOP_SECTION.width();
            int bodyW_ = INTERIOR_BODY_WIDTH;
            int minSectionWidth = Math.max(headerW_, bodyW_);

            // Determine if the chosen scale fits in 1 or 2 rows
            int scaleSpacing = POOL_SPACING_X * (displayCount - 1);
            int scaleRows =
                    (displayCount * minSectionWidth * this.globalPoolScale + scaleSpacing <= contentWidth) ? 1 : 2;

            int spacingTotal = (scaleRows > 1) ? ROW_SPACING_Y : 0;
            int totalAvailableHeight = this.height - MARGIN_Y - BOTTOM_PADDING - spacingTotal;
            int rowHeightWithSpacing = (totalAvailableHeight / scaleRows) + spacingTotal;
            int rowYOffset = row * rowHeightWithSpacing;

            int rowTopY = (rows == 1)
                    ? (this.height - (int) (this.tallestNaturalHeight * this.globalPoolScale)) / 2
                    : MARGIN_Y + rowYOffset;
            int itemsStartY = rowTopY + (int) (headerH * 0.69);

            createItemButtons(currentX, itemsStartY, pool, sectionWidth, poolScale);
        }
    }

    private void renderPoolHeader(int startX, int startY, int sectionWidth, double poolScale, String title) {
        int headerW = (int) (Sprite.LOOTRUN_POOL_TOP_SECTION.width() * poolScale);
        int headerH = (int) (Sprite.LOOTRUN_POOL_TOP_SECTION.height() * poolScale);
        int headerX = startX + (sectionWidth - headerW) / 2;
        int headerY = startY - (int) (headerH * 0.69);

        if (activeType == RewardType.LOOTRUN) {
            this.addRenderableWidget(
                    new ImageWidget(headerX, headerY, headerW, headerH, Sprite.LOOTRUN_POOL_TOP_SECTION));
        } else {
            this.addRenderableWidget(new ImageWidget(headerX, headerY, headerW, headerH, Sprite.RAID_POOL_TOP_SECTION));
        }

        int titleWidth = (int) (this.font.width(title) * poolScale);
        int plaqueY = headerY + (int) (7 * poolScale);
        int titleX = headerX + (headerW - titleWidth) / 2;
        this.addRenderableWidget(
                new TextWidget(titleX, plaqueY, Component.literal(title), 0xFFFFFFFF, (float) poolScale));
    }

    private void createItemButtons(int startX, int startY, RewardPool pool, int totalWidth, double poolScale) {
        RewardService.INSTANCE
                .getItems(pool)
                .thenAccept(items -> Minecraft.getInstance().execute(() -> {
                    if (getActivePools().stream().noneMatch(p -> p == pool)) return;

                    List<SimpleItem> filteredItems = items.stream()
                            .filter(this::matchesFilters)
                            .filter(this::isDisplayable)
                            .toList();

                    List<SectionData> sections = buildSections(filteredItems);
                    // Filter out sections that have no items
                    List<SectionData> activeSections =
                            sections.stream().filter(sd -> !sd.items.isEmpty()).toList();
                    renderSectionsCommon(startX, startY, activeSections, totalWidth, poolScale, pool);
                }));
    }

    private int renderSection(
            int startX, int startY, String title, List<SimpleItem> items, int sectionWidth, double poolScale) {
        if (items.isEmpty()) return startY;

        // Render header
        int headerW = (int) (Sprite.POOL_MIDDLE_SECTION_HEADER.width() * poolScale);
        int headerH = (int) (Sprite.POOL_MIDDLE_SECTION_HEADER.height() * poolScale);
        int headerX = startX + (sectionWidth - headerW) / 2;
        int headerY = startY;
        this.addRenderableWidget(
                new ImageWidget(headerX, headerY, headerW, headerH, Sprite.POOL_MIDDLE_SECTION_HEADER));

        // Section Title centered in upper area
        int titleX = headerX + Math.max(1, (int) (8 * poolScale));
        int titleY = headerY + Math.max(1, (int) (4 * poolScale)); // Offset to be in the "upper area"
        this.addRenderableWidget(
                new TextWidget(titleX, titleY, Component.literal(title), 0xFFFFFFFF, (float) poolScale));

        int interiorWidth = (int) (INTERIOR_BODY_WIDTH * poolScale); // The "body" width where items sit
        int gridWidth = (int) ((ITEMS_PER_ROW * BASE_PITCH - (BASE_PITCH - BASE_ITEM_SIZE)) * poolScale);
        // We center the grid within the interior body width, not the full sectionWidth
        int bodyX = startX + (sectionWidth - interiorWidth) / 2;
        int leftPad = bodyX + Math.max(0, (interiorWidth - gridWidth) / 2);

        int rows = (int) Math.ceil(items.size() / (double) ITEMS_PER_ROW);

        // Middle Section Backgrounds (for additional rows only)
        int middleW = headerW; // Match header width
        int middleH = (int) (Sprite.POOL_MIDDLE_SECTION.height() * poolScale);
        int middleX = headerX;

        // Render additional row backgrounds (if rows > 1)
        for (int r = 1; r < rows; r++) {
            int rowY = headerY + headerH + (r - 1) * middleH;
            this.addRenderableWidget(new ImageWidget(middleX, rowY, middleW, middleH, Sprite.POOL_MIDDLE_SECTION));
        }

        int itemSize = (int) (BASE_ITEM_SIZE * poolScale);
        int pitch = (int) (BASE_PITCH * poolScale);

        for (int i = 0; i < items.size(); i++) {
            SimpleItem item = items.get(i);
            int row = i / ITEMS_PER_ROW;
            int col = i % ITEMS_PER_ROW;

            int x = leftPad + col * pitch;
            int y;
            if (row == 0) {
                // First row is inside the header (in the lower area)
                // Middle section header height is 41 natural; item is 16;
                // We want to center the 16px item in the lower part below the title.
                y = headerY + headerH - (int) (18 * poolScale);
            } else {
                // Additional rows are inside their respective middle section backgrounds (22
                // natural)
                y = headerY + headerH + (row - 1) * middleH + (middleH - itemSize) / 2 + 2;
            }

            WynnventoryButton button = createRewardButton(x, y, itemSize, item);
            this.addRenderableWidget(button);
            itemWidgets.add(button);
        }

        return headerY + headerH + (rows > 1 ? (rows - 1) * middleH : 0);
    }

    private void renderBottomSection(int startX, int startY, int sectionWidth, double poolScale) {
        int bottomW = (int) (Sprite.POOL_BOTTOM_SECTION.width() * poolScale);
        int bottomH = (int) (Sprite.POOL_BOTTOM_SECTION.height() * poolScale);
        int bottomX = startX + (sectionWidth - bottomW) / 2;
        int bottomY = startY;

        this.addRenderableWidget(new ImageWidget(bottomX, bottomY, bottomW, bottomH, Sprite.POOL_BOTTOM_SECTION));
    }

    private void addFilterButton(
            String label, Sprite icon, BooleanSupplier getter, Consumer<Boolean> setter, int x, int y, int w) {
        this.addRenderableWidget(new FilterButton(x, y, w, 16, label, icon, getter, setter, () -> {
            try {
                ModConfig.getInstance().save();
            } catch (IOException e) {
                ChatUtils.error("Failed to save filter settings.");
                WynnventoryMod.logError("Failed to save filter settings.", e);
            }
            this.triggerRecalc();
        }));
    }

    private boolean matchesFilters(SimpleItem item) {
        RewardScreenSettings s = ModConfig.getInstance().getRewardScreenSettings();

        return switch (item.getRarityEnum()) {
            case GearTier.MYTHIC -> s.isShowMythic();
            case GearTier.FABLED -> s.isShowFabled();
            case GearTier.LEGENDARY -> s.isShowLegendary();
            case GearTier.RARE -> s.isShowRare();
            case GearTier.UNIQUE -> s.isShowUnique();
            default -> s.isShowCommon();
        };
    }

    private List<RewardPool> getActivePools() {
        return Stream.of(RewardPool.values())
                .filter(pool -> pool.getType() == activeType)
                .toList();
    }

    private int getContentWidth() {
        return this.width - SIDEBAR_WIDTH - 2 * NAV_BUTTON_WIDTH - IMAGE_BUTTON_PADDING_X - MARGIN_X;
    }

    private int getCurrentColumns(double scale) {
        // Determine how many pool columns can fit based on available width and current
        // scale.
        // We use the larger of the header width and the interior body width as the
        // minimum section footprint.
        int contentWidth = getContentWidth();

        int headerW = (int) (Sprite.LOOTRUN_POOL_TOP_SECTION.width() * scale);
        int bodyW = (int) (INTERIOR_BODY_WIDTH * scale);
        int minSectionWidth = Math.max(headerW, bodyW);

        // Account for spacing between columns: N columns need (N-1) gaps
        // contentWidth >= N * minSectionWidth + (N-1) * POOL_SPACING_X
        int cols = Math.max(1, (contentWidth + POOL_SPACING_X) / Math.max(1, minSectionWidth + POOL_SPACING_X));
        return cols;
    }

    private int getCurrentColumns() {
        if (!this.scaleReady) return 5; // Fallback during early init; finalized after scale is ready
        return getCurrentColumns(this.globalPoolScale);
    }

    private boolean isDisplayable(SimpleItem item) {
        if (RewardIcon.of(item) != null) return true;

        GuideItemStack stack = getGuideItemStack(item);
        return stack != null && !stack.isEmpty();
    }

    /** Only call this for items that are {@link #isDisplayable displayable}. */
    private WynnventoryButton createRewardButton(int x, int y, int size, SimpleItem item) {
        RewardIcon icon = RewardIcon.of(item);
        if (icon != null) return new RewardIconButton(x, y, size, size, icon, item);

        return new ItemButton<>(x, y, size, size, getGuideItemStack(item), item);
    }

    private GuideItemStack getGuideItemStack(SimpleItem item) {
        if (item instanceof SimpleTierItem s) {
            String suffix = switch (s.getItemTypeEnum()) {
                case POWDER -> " " + s.getTier();
                case AMPLIFIER -> " " + MathUtils.toRoman(s.getTier());
                default -> "";
            };
            if (!suffix.isEmpty()) {
                return wynnItemsByName.get(s.getName() + suffix);
            }
        }
        return wynnItemsByName.get(item.getName());
    }

    // === Vertical-first scaling ===
    private void recalcScaleAsync() {
        if (isCompactMode()) {
            this.scaleReady = true;
            this.recalculating = false;
            this.minecraft.execute(this::rebuildWidgets);
            return;
        }
        this.recalculating = true;
        List<RewardPool> pools = getActivePools();
        if (pools.isEmpty()) {
            this.globalPoolScale = 1.0;
            this.scaleReady = true;
            this.recalculating = false;
            this.populateItemWidgets();
            return;
        }

        AtomicInteger remaining = new AtomicInteger(pools.size());
        Map<RewardPool, List<SimpleItem>> itemsByPool = new EnumMap<>(RewardPool.class);

        for (RewardPool pool : pools) {
            RewardService.INSTANCE
                    .getItems(pool)
                    .whenComplete((items, ex) -> Minecraft.getInstance().execute(() -> {
                        if (ex != null) {
                            itemsByPool.put(pool, List.of());
                        } else {
                            // Apply current filters so scaling matches visible content
                            List<SimpleItem> forScaling = items.stream()
                                    .filter(this::matchesFilters)
                                    .filter(this::isDisplayable)
                                    .toList();
                            itemsByPool.put(pool, forScaling);
                        }

                        if (remaining.decrementAndGet() == 0) {
                            finalizeScale(pools, itemsByPool);
                        }
                    }));
        }
    }

    private void finalizeScale(List<RewardPool> pools, Map<RewardPool, List<SimpleItem>> itemsByPool) {
        // All pools loaded; compute tallest natural height
        double tallest = 0.0;
        for (RewardPool p : pools) {
            List<SimpleItem> list = itemsByPool.getOrDefault(p, List.of());
            double h = computeNaturalPoolHeight(list);
            if (h > tallest) tallest = h;
        }
        this.tallestNaturalHeight = tallest;

        if (this.tallestNaturalHeight <= 0) {
            this.tallestNaturalHeight =
                    Sprite.LOOTRUN_POOL_TOP_SECTION.height() * TOP_AWNING_OVERLAP + Sprite.POOL_BOTTOM_SECTION.height();
        }

        // --- Multi-row scaling optimization ---
        // We want the largest possible scale that fits the displayed pools within at most 2 rows.
        // We iterate because the number of columns (and thus displayCount) depends on the scale,
        // and the scale depends on displayCount.

        int headerW = Sprite.LOOTRUN_POOL_TOP_SECTION.width();
        int bodyW = INTERIOR_BODY_WIDTH;
        int minSectionWidth = Math.max(headerW, bodyW);
        int contentWidth = getContentWidth();
        int totalAvailableHeight = this.height - MARGIN_Y - BOTTOM_PADDING;
        int configMaxPerPage = ModConfig.getInstance().getRewardScreenSettings().getMaxPoolsPerPage();

        // Iteratively converge: compute scale, then re-derive displayCount at that scale
        double computedScale = 1.0;
        for (int iter = 0; iter < 5; iter++) {
            int cols = getCurrentColumns(computedScale);
            int maxPerPage = Math.min(configMaxPerPage, 2 * cols);
            int displayCount = Math.min(maxPerPage, pools.size());

            // Option 1: Try to fit displayed pools in 1 row
            int spacing1 = POOL_SPACING_X * Math.max(0, displayCount - 1);
            double s1Vert = (double) totalAvailableHeight / this.tallestNaturalHeight;
            double s1Horiz = (double) (contentWidth - spacing1) / (displayCount * minSectionWidth);
            double scale1 = Math.min(1.0, Math.min(s1Vert, s1Horiz));

            // Option 2: Try to fit displayed pools in 2 rows
            int poolsPerRow2 = (int) Math.ceil(displayCount / 2.0);
            int spacing2 = POOL_SPACING_X * Math.max(0, poolsPerRow2 - 1);
            double s2Vert = (double) (totalAvailableHeight - ROW_SPACING_Y) / (2.0 * this.tallestNaturalHeight);
            double s2Horiz = (double) (contentWidth - spacing2) / (poolsPerRow2 * minSectionWidth);
            double scale2 = Math.min(1.0, Math.min(s2Vert, s2Horiz));

            double newScale = Math.max(scale1, scale2);
            if (Math.abs(newScale - computedScale) < 0.001) {
                computedScale = newScale;
                break;
            }
            computedScale = newScale;
        }

        this.globalPoolScale = computedScale;

        this.scaleReady = true;
        this.recalculating = false;

        // If multiple resizes happened during calculation, run one more pass
        if (this.pendingRecalc) {
            this.pendingRecalc = false;
            this.minecraft.execute(this::recalcScaleAsync);
            return;
        }

        // Rebuild to apply scale across layout
        this.minecraft.execute(this::rebuildWidgets);
    }

    private double computeNaturalPoolHeight(List<SimpleItem> items) {
        // Sections depend on active type; itemsPerRow is fixed 9
        int headerH = Sprite.POOL_MIDDLE_SECTION_HEADER.height(); // 41
        int middleH = Sprite.POOL_MIDDLE_SECTION.height(); // 22
        int bottomH = Sprite.POOL_BOTTOM_SECTION.height(); // 13
        double topOverlap = Sprite.LOOTRUN_POOL_TOP_SECTION.height() * TOP_AWNING_OVERLAP;

        int sectionsHeight = 0;
        List<SectionData> sections = buildSections(items);
        for (SectionData sd : sections) {
            if (sd.items.isEmpty()) continue;
            sectionsHeight += sectionHeightForCount(sd.items.size(), ITEMS_PER_ROW, headerH, middleH);
        }
        if (sectionsHeight == 0) return topOverlap + bottomH; // minimal footprint
        return topOverlap + sectionsHeight + bottomH;
    }

    private int sectionHeightForCount(int count, int itemsPerRow, int headerH, int middleH) {
        if (count <= 0) return 0;
        int rows = (int) Math.ceil(count / (double) itemsPerRow);
        return headerH + Math.max(0, (rows - 1) * middleH);
    }

    // --- Common section building and rendering helpers ---
    private List<SectionData> buildSections(List<SimpleItem> items) {
        List<SectionData> sections = new ArrayList<>();
        if (activeType == RewardType.RAID) {
            Map<SimpleItemType, List<SimpleItem>> grouped = new EnumMap<>(SimpleItemType.class);
            for (SimpleItem item : items) {
                SimpleItemType type = item.getItemTypeEnum();
                grouped.computeIfAbsent(type, k -> new ArrayList<>()).add(item);
            }

            sections.add(new SectionData("Aspects", grouped.getOrDefault(SimpleItemType.ASPECT, List.of())));
            sections.add(new SectionData("Tomes", grouped.getOrDefault(SimpleItemType.TOME, List.of())));
            // Charms share the gear section; filtering keeps the service's type-then-name order
            sections.add(new SectionData(
                    "Gear",
                    items.stream()
                            .filter(i -> GEAR_SECTION_TYPES.contains(i.getItemTypeEnum()))
                            .toList()));
            sections.add(new SectionData(
                    "Misc",
                    items.stream()
                            .filter(i -> !SECTIONED_RAID_TYPES.contains(i.getItemTypeEnum()))
                            .toList()));
        } else { // LOOTRUN by rarity tiers
            Map<GearTier, List<SimpleItem>> groupedByRarity = new EnumMap<>(GearTier.class);
            for (SimpleItem item : items) {
                groupedByRarity
                        .computeIfAbsent(item.getRarityEnum(), k -> new ArrayList<>())
                        .add(item);
            }
            GearTier[] tiers = new GearTier[] {
                GearTier.MYTHIC, GearTier.FABLED, GearTier.LEGENDARY, GearTier.RARE, GearTier.UNIQUE, GearTier.NORMAL
            };
            for (GearTier tier : tiers) {
                List<SimpleItem> tierItems = groupedByRarity.getOrDefault(tier, new ArrayList<>());
                sections.add(new SectionData(tier.getName(), tierItems));
            }
        }
        return sections;
    }

    private void renderSectionsCommon(
            int startX, int startY, List<SectionData> sections, int totalWidth, double poolScale, RewardPool pool) {
        int currentY = startY;
        for (SectionData sd : sections) {
            currentY = renderSection(startX, currentY, sd.title, sd.items, totalWidth, poolScale);
        }
        renderBottomSection(startX, currentY, totalWidth, poolScale);
        renderPoolHeader(startX, startY, totalWidth, poolScale, pool.getShortName());
    }

    private List<GuideDungeonKeyItemStack> getDungeonKeyItemStacks() {
        List<GuideDungeonKeyItemStack> dungeonStacks = new ArrayList<>();
        for (Dungeon dungeon : Dungeon.values()) {
            if (dungeon.doesExist()) {
                dungeonStacks.add(new GuideDungeonKeyItemStack(dungeon, false, false));
                dungeonStacks.add(new GuideDungeonKeyItemStack(dungeon, false, true));
            }

            if (dungeon.doesCorruptedExist()) {
                dungeonStacks.add(new GuideDungeonKeyItemStack(dungeon, true, false));

                if (dungeon == Dungeon.LOST_SANCTUARY) { // Wynncraft jank... Hopefully forgery gets redone soon
                    dungeonStacks.add(new GuideDungeonKeyItemStack(dungeon, true, true));
                }
            }
        }

        return dungeonStacks;
    }

    // === Compact layout methods ===

    private <T extends WynnventoryButton> void addCompactContentWidget(T widget) {
        this.addWidget(widget);
        compactClippedWidgets.add(widget);
    }

    private int getCompactContentWidth() {
        return this.width - COMPACT_SIDEBAR_WIDTH - 20 - COMPACT_LEFT_MARGIN;
    }

    private void populateCompactLayout() {
        List<RewardPool> pools = getActivePools();
        if (pools.isEmpty()) return;

        this.compactHeaderHeight = (int) Math.ceil(this.font.lineHeight * COMPACT_HEADER_LABEL_SCALE) + 3;
        this.compactPools = pools;
        int contentWidth = getCompactContentWidth();
        int poolCount = pools.size();

        int colWidth =
                Math.max(COMPACT_COL_MIN_WIDTH, (contentWidth - (poolCount - 1) * COMPACT_COL_SPACING) / poolCount);
        int totalWidth = poolCount * colWidth + (poolCount - 1) * COMPACT_COL_SPACING;
        int startX = (contentWidth - totalWidth) / 2 + COMPACT_LEFT_MARGIN;

        this.compactStartX = startX;
        this.compactColWidth = colWidth;

        for (int i = 0; i < pools.size(); i++) {
            RewardPool pool = pools.get(i);
            int colX = startX + i * (colWidth + COMPACT_COL_SPACING);
            int colLeft = colX - 2;
            int colTop = MARGIN_Y;
            int colW = colWidth + 4;
            int colH = this.height - MARGIN_Y - BOTTOM_PADDING;
            int borderColor = 0x80808080;

            // Header background (light gray semi-opaque)
            this.addRenderableWidget(new RectWidget(colLeft, colTop, colW, compactHeaderHeight, borderColor));

            // Column border (skip right border on non-last columns to avoid doubling)
            this.addRenderableWidget(new RectWidget(colLeft, colTop + colH - 1, colW, 1, borderColor)); // bottom
            this.addRenderableWidget(new RectWidget(colLeft, colTop, 1, colH, borderColor)); // left
            if (i == pools.size() - 1) {
                this.addRenderableWidget(new RectWidget(colLeft + colW - 1, colTop, 1, colH, borderColor)); // right
            }

            // Pool name header
            Component poolName = Component.literal(pool.getShortName());
            int poolTextW = (int) (this.font.width(poolName) * COMPACT_HEADER_LABEL_SCALE);
            int titleX = colX + (colWidth - poolTextW) / 2;
            this.addRenderableWidget(
                    new TextWidget(titleX, colTop + 2, poolName, 0xFFFFFFFF, COMPACT_HEADER_LABEL_SCALE));

            createCompactColumn(colX, colTop + compactHeaderHeight + 2, colWidth, pool);
        }
    }

    private void createCompactColumn(int x, int topY, int colWidth, RewardPool pool) {
        int scrollOffset = compactScrollOffsets.getOrDefault(pool, 0);

        RewardService.INSTANCE
                .getItems(pool)
                .thenAccept(items -> Minecraft.getInstance().execute(() -> {
                    if (getActivePools().stream().noneMatch(p -> p == pool)) return;

                    List<SimpleItem> filtered = items.stream()
                            .filter(this::matchesFilters)
                            .filter(this::isDisplayable)
                            .toList();

                    List<SectionData> sections = buildSections(filtered);
                    renderCompactSections(x, topY, colWidth, sections, pool, scrollOffset);
                }));
    }

    private void renderCompactSections(
            int x, int topY, int colWidth, List<SectionData> sections, RewardPool pool, int scrollOffset) {
        int itemsPerRow = Math.max(1, colWidth / COMPACT_ITEM_PITCH);
        int gridWidth = itemsPerRow * COMPACT_ITEM_PITCH;
        int leftPad = x + (colWidth - gridWidth) / 2;

        int viewportTop = MARGIN_Y;
        int viewportBottom = this.height - BOTTOM_PADDING;

        int currentY = topY - scrollOffset;

        boolean firstSection = true;
        for (SectionData sd : sections) {
            if (sd.items.isEmpty()) continue;

            // Thin separator line between sections
            if (!firstSection) {
                int sepY = currentY;
                if (sepY > viewportTop && sepY < viewportBottom) {
                    addCompactContentWidget(new RectWidget(x + 2, sepY, colWidth - 4, 1, 0x20FFFFFF));
                }
                currentY += 3;
            }
            firstSection = false;

            // Section label
            int labelY = currentY;
            if (labelY + COMPACT_SECTION_HEADER_HEIGHT > viewportTop && labelY < viewportBottom) {
                addCompactContentWidget(new TextWidget(
                        x + 2, labelY + 1, Component.literal(sd.title), 0xFFFFFFFF, COMPACT_SECTION_LABEL_SCALE));
            }
            currentY += COMPACT_SECTION_HEADER_HEIGHT;

            // Items in grid
            int rows = (int) Math.ceil(sd.items.size() / (double) itemsPerRow);
            for (int i = 0; i < sd.items.size(); i++) {
                int row = i / itemsPerRow;
                int col = i % itemsPerRow;
                int itemX = leftPad + col * COMPACT_ITEM_PITCH;
                int itemY = currentY + row * COMPACT_ITEM_PITCH;

                if (itemY + COMPACT_ITEM_SIZE > viewportTop && itemY < viewportBottom) {
                    WynnventoryButton button = createRewardButton(itemX, itemY, COMPACT_ITEM_SIZE, sd.items.get(i));
                    addCompactContentWidget(button);
                    itemWidgets.add(button);
                }
            }
            currentY += rows * COMPACT_ITEM_PITCH + 2;
        }

        // Track total content height for scroll clamping
        int totalContentHeight = (currentY + scrollOffset) - topY;
        compactContentHeights.put(pool, totalContentHeight);
    }

    private boolean handleCompactScroll(double mouseX, double amountY) {
        if (compactPools.isEmpty()) return false;

        for (int i = 0; i < compactPools.size(); i++) {
            int colX = compactStartX + i * (compactColWidth + COMPACT_COL_SPACING);
            if (mouseX >= colX && mouseX < colX + compactColWidth) {
                RewardPool pool = compactPools.get(i);
                int current = compactScrollOffsets.getOrDefault(pool, 0);
                int scrollAmount = (int) (amountY * -20);
                int newOffset = current + scrollAmount;

                // Clamp scroll
                int viewportHeight = this.height - MARGIN_Y - BOTTOM_PADDING - compactHeaderHeight - 2;
                int contentHeight = compactContentHeights.getOrDefault(pool, 0);
                int maxScroll = Math.max(0, contentHeight - viewportHeight);
                newOffset = Math.max(0, Math.min(newOffset, maxScroll));

                compactScrollOffsets.put(pool, newOffset);
                this.rebuildWidgets();
                return true;
            }
        }
        return false;
    }

    // Lightweight inner model to represent a visual section in a pool
    private static class SectionData {
        final String title;
        final List<SimpleItem> items;

        SectionData(String title, List<SimpleItem> items) {
            this.title = title;
            this.items = items;
        }
    }
}
