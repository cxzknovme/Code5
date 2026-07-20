package me.knovme.code5.client.screen;

import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;

import java.util.ArrayList;
import java.util.List;

/**
 * Сопоставляет реальные слоты игрока (из ванильного InventoryMenu) с ячейками
 * сетки. Хранилище (27 слотов) и хотбар (9 слотов) — отдельные списки, каждый
 * со своими координатами (ряд/колонка) относительно СВОЕЙ панели; по экрану их
 * разносит уже {@link Code5InventoryScreen}.
 */
public final class PlayerInventorySlots {

    public record Entry(Slot slot, int col, int row) {
    }

    private PlayerInventorySlots() {
    }

    public static List<Entry> storageEntries(InventoryMenu menu) {
        List<Entry> entries = new ArrayList<>();
        int count = InventoryMenu.INV_SLOT_END - InventoryMenu.INV_SLOT_START; // 27
        for (int i = 0; i < count; i++) {
            Slot slot = menu.getSlot(InventoryMenu.INV_SLOT_START + i);
            entries.add(new Entry(slot, i % InventoryGridLayout.COLS, i / InventoryGridLayout.COLS));
        }
        return entries;
    }

    /**
     * Слоты брони. В ванильном меню это индексы 5..8 строго сверху вниз:
     * шлем, нагрудник, поножи, ботинки — порядок совпадает с нашими иконками.
     */
    public static List<Slot> armorSlots(InventoryMenu menu) {
        List<Slot> slots = new ArrayList<>();
        for (int i = InventoryMenu.ARMOR_SLOT_START; i < InventoryMenu.ARMOR_SLOT_END; i++) {
            slots.add(menu.getSlot(i));
        }
        return slots;
    }

    public static List<Entry> hotbarEntries(InventoryMenu menu) {
        List<Entry> entries = new ArrayList<>();
        int count = InventoryMenu.USE_ROW_SLOT_END - InventoryMenu.USE_ROW_SLOT_START; // 9
        for (int i = 0; i < count; i++) {
            Slot slot = menu.getSlot(InventoryMenu.USE_ROW_SLOT_START + i);
            entries.add(new Entry(slot, i, 0));
        }
        return entries;
    }
}
