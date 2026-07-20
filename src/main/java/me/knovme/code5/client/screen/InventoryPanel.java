package me.knovme.code5.client.screen;

import me.knovme.code5.Code5;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * Фоновые текстуры инвентаря: панель хранилища 9x3 и отдельная полоска
 * хотбара 9x1 — раздельно, с зазором между ними, как в ванильном инвентаре.
 * Размер отрисовки передаётся отдельно от нативного (позволяет экрану
 * подгонять масштаб под размер окна).
 */
public final class InventoryPanel {

    private static final ResourceLocation STORAGE_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Code5.MOD_ID, "textures/hud/inventory_storage.png");
    private static final ResourceLocation HOTBAR_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Code5.MOD_ID, "textures/hud/inventory_hotbar.png");

    public static final int STORAGE_ROWS = 3;
    public static final int HOTBAR_ROWS = 1;

    public static final int WIDTH = InventoryGridLayout.panelWidth();
    public static final int STORAGE_HEIGHT = InventoryGridLayout.panelHeight(STORAGE_ROWS);
    public static final int HOTBAR_HEIGHT = InventoryGridLayout.panelHeight(HOTBAR_ROWS);

    private InventoryPanel() {
    }

    public static void renderStorage(GuiGraphics graphics, int x, int y, int drawWidth, int drawHeight) {
        graphics.blit(STORAGE_TEXTURE, x, y, drawWidth, drawHeight, 0.0F, 0.0F, WIDTH, STORAGE_HEIGHT, WIDTH, STORAGE_HEIGHT);
    }

    public static void renderHotbar(GuiGraphics graphics, int x, int y, int drawWidth, int drawHeight) {
        graphics.blit(HOTBAR_TEXTURE, x, y, drawWidth, drawHeight, 0.0F, 0.0F, WIDTH, HOTBAR_HEIGHT, WIDTH, HOTBAR_HEIGHT);
    }
}
