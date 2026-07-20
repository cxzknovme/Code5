package me.knovme.code5.client.screen;

/**
 * Геометрия ячеек сетки — повторяет параметры, которыми сгенерированы
 * текстуры inventory_storage.png / inventory_hotbar.png (общая рамка +
 * общие разделители), чтобы реальные предметы рисовались ровно внутри ячеек.
 * Обе панели используют одинаковый размер ячейки, поэтому колонки совпадают.
 */
public final class InventoryGridLayout {

    public static final int COLS = 9;

    private static final int OUTER = 6;   // толщина внешней рамки
    private static final int CELL = 14;   // размер плоской зоны ячейки
    private static final int DIV = 4;     // толщина разделителя между ячейками

    private InventoryGridLayout() {
    }

    public static int cellSize() {
        return CELL;
    }

    public static int cellLeft(int col) {
        return OUTER + col * (CELL + DIV);
    }

    public static int cellTop(int row) {
        return OUTER + row * (CELL + DIV);
    }

    public static int panelWidth() {
        return COLS * CELL + (COLS - 1) * DIV + 2 * OUTER;
    }

    public static int panelHeight(int rows) {
        return rows * CELL + (rows - 1) * DIV + 2 * OUTER;
    }
}
