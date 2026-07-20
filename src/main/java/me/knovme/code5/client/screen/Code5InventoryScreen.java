package me.knovme.code5.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Экран инвентаря вместо ванильного: вся панель обрамлена декоративной
 * рамкой (9-slice, укрупнена) с крупным заголовком, наплывающим на верхнюю
 * границу. Внутри — 3D-модель игрока (следит за курсором), слева от неё
 * вплотную стоит колонка артефактов (4 заготовки под будущую систему, без
 * хранения предметов). Правая сторона от модели пустая.
 *
 * Вкладки-фильтры — вертикальный столбец слева от панели хранилища,
 * растянутый по всей её высоте (от верхнего края хранилища 9x3 до нижнего
 * края хотбара 9x1, включая зазор между ними).
 *
 * Весь блок автоматически уменьшается, если не помещается на экране.
 *
 * Использует тот же {@link InventoryMenu}, что и ванильный инвентарь — поэтому
 * предметы настоящие. Клики идут через {@code gameMode.handleInventoryMouseClick}
 * (а не напрямую через меню) — это и применяет действие локально, и отправляет
 * пакет на сервер. Клавиши 1-9 перебрасывают предмет из наведённого слота в
 * соответствующий слот хотбара.
 *
 * Вкладки-фильтры не прячут реальные слоты — несовпадающие с фильтром предметы
 * просто затемняются, кликать по ним по-прежнему можно.
 */
public class Code5InventoryScreen extends AbstractContainerScreen<InventoryMenu> {

    private static final int MODEL_H = 230;        // высота области модели (при scale=1.0)
    private static final int GAP = 12;             // зазор модель ↔ хранилище
    private static final int HOTBAR_GAP = 10;      // зазор хранилище ↔ хотбар
    private static final int BLOCK_UP = 20;        // сдвиг всего блока выше центра
    private static final int ITEM_SIZE = 16;       // размер иконки предмета (до масштаба)

    private static final int EQUIP_CELL = 24;              // размер ячейки артефакта
    private static final int EQUIP_SLOT_GAP = 4;           // зазор между ячейками внутри колонки
    private static final int EQUIP_TO_MODEL_GAP = 2;       // зазор между колонкой артефактов и моделью
    private static final int ARTIFACT_SLOT_COUNT = 4;      // заготовка: пока без хранения предметов

    private static final int CONTENT_PADDING = 18;         // отступ содержимого от рамки
    private static final int TOP_CONTENT_GAP = 40;         // отступ сверху — под укрупнённый заголовок
    private static final int TAB_COLUMN_GAP = 6;           // зазор между колонкой вкладок и панелью хранилища
    private static final int INFO_PANEL_GAP = 8;           // зазор между рамкой инвентаря и панелью предмета

    private static final float TITLE_BOOST = 2.2F;         // заголовок увеличен сильнее общего масштаба
    private static final float FRAME_BOOST = 1.6F;         // рамка (толщина бордюра/углы) тоже увеличена

    private static final float MAX_WIDTH_FRACTION = 0.9F;  // не шире 90% экрана
    private static final float MAX_HEIGHT_FRACTION = 0.85F; // не выше 85% экрана
    private static final float MIN_SCALE = 0.5F;           // не сжимать сильнее половины

    private final List<PlayerInventorySlots.Entry> storageEntries;
    private final List<PlayerInventorySlots.Entry> hotbarEntries;
    private final List<Slot> armorSlots;

    private InventoryFilter activeFilter = InventoryFilter.ALL;

    private float scale = 1.0F;
    private int panelLeft;
    private int tabColumnLeft;
    private int tabColumnWidth;
    private int storageTop;
    private int hotbarTop;
    private int modelHeight;

    public Code5InventoryScreen(InventoryMenu menu, Inventory inventory) {
        super(menu, inventory, Component.empty());
        this.storageEntries = PlayerInventorySlots.storageEntries(menu);
        this.hotbarEntries = PlayerInventorySlots.hotbarEntries(menu);
        this.armorSlots = PlayerInventorySlots.armorSlots(menu);
    }

    @Override
    protected void init() {
        super.init();

        int equipGutter = CONTENT_PADDING + EQUIP_CELL + EQUIP_TO_MODEL_GAP;
        int nativeTotalW = equipGutter + InventoryPanel.WIDTH + equipGutter; // справа — пустой зазор той же ширины, для симметрии рамки
        int nativeTotalH = TOP_CONTENT_GAP + MODEL_H + GAP
                + InventoryPanel.STORAGE_HEIGHT + HOTBAR_GAP + InventoryPanel.HOTBAR_HEIGHT + CONTENT_PADDING;

        float scaleW = (this.width * MAX_WIDTH_FRACTION) / nativeTotalW;
        float scaleH = (this.height * MAX_HEIGHT_FRACTION) / nativeTotalH;
        this.scale = Math.max(MIN_SCALE, Math.min(1.0F, Math.min(scaleW, scaleH)));

        this.imageWidth = scaled(nativeTotalW);
        this.modelHeight = scaled(MODEL_H);
        this.imageHeight = scaled(TOP_CONTENT_GAP) + modelHeight + scaled(GAP)
                + scaled(InventoryPanel.STORAGE_HEIGHT) + scaled(HOTBAR_GAP) + scaled(InventoryPanel.HOTBAR_HEIGHT) + scaled(CONTENT_PADDING);

        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2 - scaled(BLOCK_UP);
        this.panelLeft = this.leftPos + scaled(equipGutter);
        this.storageTop = this.topPos + scaled(TOP_CONTENT_GAP) + modelHeight + scaled(GAP);
        this.hotbarTop = this.storageTop + scaled(InventoryPanel.STORAGE_HEIGHT) + scaled(HOTBAR_GAP);

        // Колонка вкладок занимает тот же левый зазор, что и артефакты чуть выше,
        // но на уровне хранилища+хотбара.
        this.tabColumnLeft = this.leftPos + scaled(CONTENT_PADDING);
        this.tabColumnWidth = this.panelLeft - this.tabColumnLeft - scaled(TAB_COLUMN_GAP);
    }

    private int scaled(int value) {
        return Math.round(value * scale);
    }

    private int tabColumnTop() {
        return this.storageTop;
    }

    private int tabColumnBottom() {
        return this.hotbarTop + scaled(InventoryPanel.HOTBAR_HEIGHT);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);

        int frameCorner = Math.round(scaled(InventoryArt.FRAME_CORNER) * FRAME_BOOST);
        NineSliceFrame.render(graphics, InventoryArt.FRAME, InventoryArt.FRAME_W, InventoryArt.FRAME_H, InventoryArt.FRAME_CORNER,
                this.leftPos, this.topPos, this.imageWidth, this.imageHeight, frameCorner);
        renderTitle(graphics);

        int modelTop = this.topPos + scaled(TOP_CONTENT_GAP);
        PlayerModelRenderer.render(graphics, this.panelLeft, modelTop, scaled(InventoryPanel.WIDTH), modelHeight, mouseX, mouseY, scale);
        renderArtifactColumn(graphics, modelTop, mouseX, mouseY);
        renderArmorColumn(graphics, modelTop, mouseX, mouseY);
        renderTabColumn(graphics, mouseX, mouseY);
        InventoryPanel.renderStorage(graphics, panelLeft, storageTop, scaled(InventoryPanel.WIDTH), scaled(InventoryPanel.STORAGE_HEIGHT));
        InventoryPanel.renderHotbar(graphics, panelLeft, hotbarTop, scaled(InventoryPanel.WIDTH), scaled(InventoryPanel.HOTBAR_HEIGHT));

        renderItems(graphics, mouseX, mouseY);
        renderItemInfoPanel(graphics, mouseX, mouseY);
        renderArtifactTooltip(graphics, modelTop, mouseX, mouseY);
        renderTabTooltip(graphics, mouseX, mouseY);
        renderScaledCarriedStack(graphics, mouseX, mouseY);
    }

    /** Панель редкости и характеристик — справа от окна инвентаря. */
    private void renderItemInfoPanel(GuiGraphics graphics, int mouseX, int mouseY) {
        if (this.minecraft == null || this.minecraft.player == null) {
            return;
        }
        Slot hovered = getHoveredSlot(mouseX, mouseY);
        if (hovered == null || hovered.getItem().isEmpty()) {
            return;
        }
        ItemInfoPanel.render(graphics, this.font, hovered.getItem(), this.minecraft.player,
                this.leftPos + this.imageWidth + INFO_PANEL_GAP,
                this.topPos + scaled(TOP_CONTENT_GAP));
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        // Фон рисуется в render(): рамка, заголовок, 3D-модель, артефакты, вкладки, панели инвентаря.
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        // Заголовок — текстура, ванильные подписи не нужны.
    }

    private void renderTitle(GuiGraphics graphics) {
        int titleW = Math.round(scaled(InventoryArt.TITLE_W) * TITLE_BOOST);
        int titleH = Math.round(scaled(InventoryArt.TITLE_H) * TITLE_BOOST);
        int titleX = this.leftPos + (this.imageWidth - titleW) / 2;
        // Центр заголовка совмещён с верхней линией рамки — заголовок как бы "лежит" на границе.
        int borderCenter = Math.round(scaled(InventoryArt.FRAME_BORDER_THICKNESS) * FRAME_BOOST) / 2;
        int titleY = this.topPos + borderCenter - titleH / 2;
        graphics.blit(InventoryArt.TITLE, titleX, titleY, titleW, titleH,
                0.0F, 0.0F, InventoryArt.TITLE_W, InventoryArt.TITLE_H, InventoryArt.TITLE_W, InventoryArt.TITLE_H);
    }

    private void renderArtifactColumn(GuiGraphics graphics, int modelTop, int mouseX, int mouseY) {
        int cellSize = scaled(EQUIP_CELL);
        int x = artifactColumnX();
        int y = modelTop + (modelHeight - artifactGroupHeight()) / 2;

        for (int i = 0; i < ARTIFACT_SLOT_COUNT; i++) {
            // ячейка — та же, что у брони, чтобы колонки читались одинаково
            graphics.blit(InventoryArt.SLOT_CELL, x, y, cellSize, cellSize,
                    0.0F, 0.0F, InventoryArt.SLOT_CELL_SIZE, InventoryArt.SLOT_CELL_SIZE,
                    InventoryArt.SLOT_CELL_SIZE, InventoryArt.SLOT_CELL_SIZE);

            if (isInside(mouseX, mouseY, x, y, cellSize, cellSize)) {
                graphics.fill(x, y, x + cellSize, y + cellSize, 0x66FFFFFF);
            }

            int iconSize = Math.round(InventoryArt.ICON_SIZE * scale);
            int inset = (cellSize - iconSize) / 2;
            graphics.blit(InventoryArt.ARTIFACT_SLOT_ICONS[i], x + inset, y + inset, iconSize, iconSize,
                    0.0F, 0.0F, InventoryArt.ICON_SIZE, InventoryArt.ICON_SIZE,
                    InventoryArt.ICON_SIZE, InventoryArt.ICON_SIZE);

            y += cellSize + scaled(EQUIP_SLOT_GAP);
        }
    }

    /** Подсказка с названием вкладки под курсором — рисуется в конце кадра. */
    private void renderTabTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        InventoryFilter[] filters = InventoryFilter.values();
        int columnTop = tabColumnTop();
        int columnHeight = tabColumnBottom() - columnTop;
        int tabHeight = columnHeight / filters.length;

        for (int i = 0; i < filters.length; i++) {
            int tabY = columnTop + i * tabHeight;
            if (isInside(mouseX, mouseY, tabColumnLeft, tabY, tabColumnWidth, tabHeight)) {
                StyledTooltip.render(graphics, this.font, filters[i].label, mouseX, mouseY, this.width);
                return;
            }
        }
    }

    /** Подсказка с названием слота артефакта под курсором. */
    private void renderArtifactTooltip(GuiGraphics graphics, int modelTop, int mouseX, int mouseY) {
        int cellSize = scaled(EQUIP_CELL);
        int x = artifactColumnX();
        int y = modelTop + (modelHeight - artifactGroupHeight()) / 2;

        for (int i = 0; i < ARTIFACT_SLOT_COUNT; i++) {
            if (isInside(mouseX, mouseY, x, y, cellSize, cellSize)) {
                StyledTooltip.render(graphics, this.font,
                        InventoryArt.ARTIFACT_SLOT_NAMES[i], mouseX, mouseY, this.width);
                return;
            }
            y += cellSize + scaled(EQUIP_SLOT_GAP);
        }
    }

    private int artifactColumnX() {
        return this.leftPos + scaled(CONTENT_PADDING);
    }

                private static boolean isInside(int mouseX, int mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    /** Колонка брони — справа от модели, симметрично артефактам слева. */
    private int armorColumnX() {
        return this.leftPos + this.imageWidth - scaled(CONTENT_PADDING) - scaled(EQUIP_CELL);
    }

    private int armorColumnTop(int modelTop) {
        return modelTop + (modelHeight - artifactGroupHeight()) / 2;
    }

    private void renderArmorColumn(GuiGraphics graphics, int modelTop, int mouseX, int mouseY) {
        int cellSize = scaled(EQUIP_CELL);
        int x = armorColumnX();
        int y = armorColumnTop(modelTop);
        int itemSize = Math.round(ITEM_SIZE * scale);
        int itemInset = (cellSize - itemSize) / 2;

        for (int i = 0; i < armorSlots.size(); i++) {
            Slot slot = armorSlots.get(i);

            // рамка ячейки — в стиле сетки хранилища
            graphics.blit(InventoryArt.SLOT_CELL, x, y, cellSize, cellSize,
                    0.0F, 0.0F, InventoryArt.SLOT_CELL_SIZE, InventoryArt.SLOT_CELL_SIZE,
                    InventoryArt.SLOT_CELL_SIZE, InventoryArt.SLOT_CELL_SIZE);

            if (isInside(mouseX, mouseY, x, y, cellSize, cellSize)) {
                graphics.fill(x, y, x + cellSize, y + cellSize, 0x66FFFFFF);
            }

            ItemStack stack = slot.getItem();
            if (stack.isEmpty()) {
                // пустой слот — приглушённый силуэт нужной части брони
                int iconSize = Math.round(InventoryArt.ICON_SIZE * scale);
                int inset = (cellSize - iconSize) / 2;
                graphics.blit(InventoryArt.ARMOR_SLOT_ICONS[i], x + inset, y + inset, iconSize, iconSize,
                        0.0F, 0.0F, InventoryArt.ICON_SIZE, InventoryArt.ICON_SIZE,
                        InventoryArt.ICON_SIZE, InventoryArt.ICON_SIZE);
            } else {
                drawScaledItem(graphics, stack, x + itemInset, y + itemInset);
            }

            y += cellSize + scaled(EQUIP_SLOT_GAP);
        }
    }

    /** Слот брони под курсором, если есть. */
    private Slot getHoveredArmorSlot(int mouseX, int mouseY) {
        int cellSize = scaled(EQUIP_CELL);
        int x = armorColumnX();
        int y = armorColumnTop(this.topPos + scaled(TOP_CONTENT_GAP));

        for (Slot slot : armorSlots) {
            if (isInside(mouseX, mouseY, x, y, cellSize, cellSize)) {
                return slot;
            }
            y += cellSize + scaled(EQUIP_SLOT_GAP);
        }
        return null;
    }

    private int artifactGroupHeight() {
        int cellSize = scaled(EQUIP_CELL);
        return ARTIFACT_SLOT_COUNT * cellSize + (ARTIFACT_SLOT_COUNT - 1) * scaled(EQUIP_SLOT_GAP);
    }

    private void renderTabColumn(GuiGraphics graphics, int mouseX, int mouseY) {
        InventoryFilter[] filters = InventoryFilter.values();
        int columnTop = tabColumnTop();
        int columnHeight = tabColumnBottom() - columnTop;
        int tabHeight = columnHeight / filters.length;
        int iconSize = Math.round(Math.min(tabColumnWidth, tabHeight) * 0.6F);

        for (int i = 0; i < filters.length; i++) {
            InventoryFilter filter = filters[i];
            int tabY = columnTop + i * tabHeight;
            boolean active = filter == activeFilter;
            boolean hovered = mouseX >= tabColumnLeft && mouseX < tabColumnLeft + tabColumnWidth
                    && mouseY >= tabY && mouseY < tabY + tabHeight;

            var background = active ? InventoryArt.TAB_SELECTED : hovered ? InventoryArt.TAB_HOVER : InventoryArt.TAB_NORMAL;
            graphics.blit(background, tabColumnLeft, tabY, tabColumnWidth, tabHeight,
                    0.0F, 0.0F, InventoryArt.TAB_W, InventoryArt.TAB_H, InventoryArt.TAB_W, InventoryArt.TAB_H);

            int iconX = tabColumnLeft + (tabColumnWidth - iconSize) / 2;
            int iconY = tabY + (tabHeight - iconSize) / 2;
            graphics.blit(filter.icon, iconX, iconY, iconSize, iconSize,
                    0.0F, 0.0F, InventoryArt.ICON_SIZE, InventoryArt.ICON_SIZE, InventoryArt.ICON_SIZE, InventoryArt.ICON_SIZE);

        }
    }

    private void renderItems(GuiGraphics graphics, int mouseX, int mouseY) {
        Slot hovered = getHoveredSlot(mouseX, mouseY);
        int cellSize = scaled(InventoryGridLayout.cellSize());
        int itemOffset = (cellSize - Math.round(ITEM_SIZE * scale)) / 2;

        for (PlayerInventorySlots.Entry entry : allEntries()) {
            int cellX = cellLeftOnScreen(entry);
            int cellY = cellTopOnScreen(entry);

            if (entry.slot() == hovered) {
                graphics.fill(cellX, cellY, cellX + cellSize, cellY + cellSize, 0x66FFFFFF);
            }

            ItemStack stack = entry.slot().getItem();
            if (!stack.isEmpty()) {
                drawScaledItem(graphics, stack, cellX + itemOffset, cellY + itemOffset);
                if (activeFilter != InventoryFilter.ALL && !activeFilter.matches(stack)) {
                    graphics.fill(cellX, cellY, cellX + cellSize, cellY + cellSize, 0x99000000);
                }
            }
        }

        // Ванильную подсказку не показываем: всё то же самое, и подробнее,
        // уже нарисовано в панели справа сверху.
    }

    private void renderScaledCarriedStack(GuiGraphics graphics, int mouseX, int mouseY) {
        ItemStack carried = this.menu.getCarried();
        if (!carried.isEmpty()) {
            drawScaledItem(graphics, carried, mouseX - ITEM_SIZE / 2, mouseY - ITEM_SIZE / 2);
        }
    }

    /** Рисует предмет ванильного размера 16x16, масштабируя матрицей под текущий scale экрана. */
    private void drawScaledItem(GuiGraphics graphics, ItemStack stack, int x, int y) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.renderItem(stack, 0, 0);
        graphics.renderItemDecorations(this.font, stack, 0, 0);
        graphics.pose().popPose();
    }

    private List<PlayerInventorySlots.Entry> allEntries() {
        List<PlayerInventorySlots.Entry> all = new ArrayList<>(storageEntries.size() + hotbarEntries.size());
        all.addAll(storageEntries);
        all.addAll(hotbarEntries);
        return all;
    }

    private boolean isHotbar(PlayerInventorySlots.Entry entry) {
        return hotbarEntries.contains(entry);
    }

    private int cellLeftOnScreen(PlayerInventorySlots.Entry entry) {
        return panelLeft + scaled(InventoryGridLayout.cellLeft(entry.col()));
    }

    private int cellTopOnScreen(PlayerInventorySlots.Entry entry) {
        int origin = isHotbar(entry) ? hotbarTop : storageTop;
        return origin + scaled(InventoryGridLayout.cellTop(entry.row()));
    }

    private Slot getHoveredSlot(int mouseX, int mouseY) {
        int cellSize = scaled(InventoryGridLayout.cellSize());
        for (PlayerInventorySlots.Entry entry : allEntries()) {
            int cellX = cellLeftOnScreen(entry);
            int cellY = cellTopOnScreen(entry);
            if (mouseX >= cellX && mouseX < cellX + cellSize && mouseY >= cellY && mouseY < cellY + cellSize) {
                return entry.slot();
            }
        }
        return getHoveredArmorSlot(mouseX, mouseY);
    }

    private InventoryFilter getClickedTab(int mouseX, int mouseY) {
        if (mouseX < tabColumnLeft || mouseX >= tabColumnLeft + tabColumnWidth) {
            return null;
        }
        InventoryFilter[] filters = InventoryFilter.values();
        int columnTop = tabColumnTop();
        int columnHeight = tabColumnBottom() - columnTop;
        int tabHeight = columnHeight / filters.length;
        int relative = mouseY - columnTop;
        if (relative < 0 || relative >= tabHeight * filters.length) {
            return null;
        }
        return filters[relative / tabHeight];
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int mx = (int) mouseX;
        int my = (int) mouseY;

        InventoryFilter clickedTab = getClickedTab(mx, my);
        if (clickedTab != null) {
            this.activeFilter = clickedTab;
            return true;
        }

        Slot hovered = getHoveredSlot(mx, my);
        if (hovered != null) {
            ClickType clickType = hasShiftDown() ? ClickType.QUICK_MOVE : ClickType.PICKUP;
            clickSlot(hovered.index, button, clickType);
            return true;
        }
        if (!this.menu.getCarried().isEmpty()) {
            clickSlot(-999, button, ClickType.PICKUP);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.minecraft != null && this.minecraft.options.keyInventory.matches(keyCode, scanCode)) {
            this.onClose();
            return true;
        }

        // Клавиши 1-9: переложить наведённый предмет в соответствующий слот хотбара.
        if (this.minecraft != null) {
            int mouseX = (int) (this.minecraft.mouseHandler.xpos() * this.width / this.minecraft.getWindow().getScreenWidth());
            int mouseY = (int) (this.minecraft.mouseHandler.ypos() * this.height / this.minecraft.getWindow().getScreenHeight());
            Slot hovered = getHoveredSlot(mouseX, mouseY);
            if (hovered != null) {
                for (int i = 0; i < this.minecraft.options.keyHotbarSlots.length; i++) {
                    if (this.minecraft.options.keyHotbarSlots[i].matches(keyCode, scanCode)) {
                        clickSlot(hovered.index, i, ClickType.SWAP);
                        return true;
                    }
                }
            }
        }

        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    /** Клик через gameMode — применяет действие локально И шлёт пакет серверу. */
    private void clickSlot(int slotId, int button, ClickType clickType) {
        if (this.minecraft != null && this.minecraft.gameMode != null && this.minecraft.player instanceof LocalPlayer player) {
            this.minecraft.gameMode.handleInventoryMouseClick(this.menu.containerId, slotId, button, clickType, player);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
