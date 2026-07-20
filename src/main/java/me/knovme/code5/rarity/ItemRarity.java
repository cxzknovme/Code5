package me.knovme.code5.rarity;

import me.knovme.code5.Code5;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Редкости предметов. Цвета — по таблице проекта.
 *
 * Каждой редкости соответствует своя рамка в
 * {@code assets/code5/textures/gui/rarity/<id>.png} (9-slice, 48x48, угол 16),
 * поэтому панель информации может растягиваться под любой размер контента.
 */
public enum ItemRarity {

    COMMON("common", "Обычный", 0xFFAAAAAA),
    UNCOMMON("uncommon", "Необычный", 0xFF55DC55),
    RARE("rare", "Редкий", 0xFF4682FF),
    EPIC("epic", "Эпический", 0xFFAF50FF),
    LEGENDARY("legendary", "Легендарный", 0xFFFFB428),
    MYTHIC("mythic", "Мифический", 0xFFFF5A3C),
    RELIC("relic", "Реликтовый", 0xFF9B1423);

    /** Размер текстуры рамки и её угла — нужны для 9-slice отрисовки. */
    public static final int FRAME_TEX_SIZE = 48;
    public static final int FRAME_CORNER = 16;

    private final String id;
    private final String displayName;
    private final int color;
    private final ResourceLocation frame;

    ItemRarity(String id, String displayName, int color) {
        this.id = id;
        this.displayName = displayName;
        this.color = color;
        this.frame = ResourceLocation.fromNamespaceAndPath(Code5.MOD_ID, "textures/gui/rarity/" + id + ".png");
    }

    public String id() {
        return id;
    }

    /** Название редкости для показа игроку. */
    public String displayName() {
        return displayName;
    }

    /** ARGB-цвет редкости — им красим название предмета и подпись. */
    public int color() {
        return color;
    }

    public ResourceLocation frame() {
        return frame;
    }

    /**
     * Редкость предмета. Пока все предметы обычные — сюда позже заедет
     * настоящая таблица (по тегам, по компоненту предмета или по датапаку).
     */
    public static ItemRarity of(ItemStack stack) {
        return COMMON;
    }
}
