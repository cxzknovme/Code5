package me.knovme.code5.client.screen;

import me.knovme.code5.Code5;
import net.minecraft.resources.ResourceLocation;

/**
 * Идентификаторы и нативные размеры пиксель-арта инвентаря — рамка экрана,
 * заголовок, фон вкладки в трёх состояниях. Иконки категорий хранятся в
 * {@link InventoryFilter}, иконка брони — отдельно, она используется и вне
 * вкладок (ячейки артефактов).
 */
public final class InventoryArt {

    private InventoryArt() {
    }

    private static ResourceLocation tex(String name) {
        return ResourceLocation.fromNamespaceAndPath(Code5.MOD_ID, "textures/hud/inventory/" + name + ".png");
    }

    public static final ResourceLocation FRAME = tex("frame");
    public static final int FRAME_W = 192;
    public static final int FRAME_H = 160;
    public static final int FRAME_CORNER = 16;          // нативный размер углового блока
    public static final int FRAME_BORDER_THICKNESS = 6; // толщина линии бордюра (для центровки заголовка)

    public static final ResourceLocation TITLE = tex("title_inventory");
    public static final int TITLE_W = 89;
    public static final int TITLE_H = 11;

    public static final ResourceLocation TAB_NORMAL = tex("tab_normal");
    public static final ResourceLocation TAB_HOVER = tex("tab_hover");
    public static final ResourceLocation TAB_SELECTED = tex("tab_selected");
    public static final int TAB_W = 64;
    public static final int TAB_H = 20;

    public static final ResourceLocation ICON_ARMOR = tex("icon_armor");
    public static final int ICON_SIZE = 16;

    /** Рамка отдельного слота — в стиле ячеек сетки хранилища. */
    public static final ResourceLocation SLOT_CELL = tex("slot_cell");
    public static final int SLOT_CELL_SIZE = 32;

    /** Иконки-заглушки пустых слотов брони, сверху вниз как в ванильном меню. */
    public static final ResourceLocation[] ARMOR_SLOT_ICONS = {
            tex("slot_helmet"),
            tex("slot_chestplate"),
            tex("slot_leggings"),
            tex("slot_boots"),
    };

    /** Слоты артефактов, сверху вниз. */
    public static final ResourceLocation[] ARTIFACT_SLOT_ICONS = {
            tex("slot_amulet"),
            tex("slot_ring"),
            tex("slot_relic"),
            tex("slot_talisman"),
    };

    public static final String[] ARTIFACT_SLOT_NAMES = {
            "Амулет", "Кольцо", "Реликвия", "Талисман",
    };
}
