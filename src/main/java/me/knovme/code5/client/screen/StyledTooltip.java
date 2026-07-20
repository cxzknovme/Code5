package me.knovme.code5.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Подсказка-ярлык в стиле мода: скруглённые (срезанные) углы и золотая рамка
 * вместо ванильной фиолетовой с острыми углами.
 *
 * Скругление собирается из трёх прямоугольников: широкого по центру и двух
 * узких по бокам с отступом сверху и снизу. На пиксельной сетке это и читается
 * как скруглённый угол — рисовать дугу тут нечем и незачем.
 */
public final class StyledTooltip {

    private static final int RADIUS = 2;
    private static final int PAD_X = 5;
    private static final int PAD_Y = 4;

    private static final int BACKDROP = 0xF01C1109;   // тёмно-коричневая подложка
    private static final int BORDER = 0xFFD08C30;     // золото рамки инвентаря
    private static final int TEXT = 0xFFEAD9BC;

    private StyledTooltip() {
    }

    /** Рисует подсказку так, чтобы она не вылезала за край экрана. */
    public static void render(GuiGraphics graphics, Font font, String text, int mouseX, int mouseY, int screenWidth) {
        int textW = font.width(text);
        int w = textW + PAD_X * 2;
        int h = font.lineHeight + PAD_Y * 2;

        int x = mouseX + 10;
        int y = mouseY - h - 4;
        if (x + w > screenWidth) {
            x = mouseX - w - 10;
        }
        if (y < 2) {
            y = mouseY + 12;
        }

        // Поднимаем над всем остальным: 3D-модель игрока пишет буфер глубины и
        // иначе перекрывает плоскую подсказку. 400 — та же высота, на которой
        // рисует подсказки ваниль.
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 400.0F);

        // рамка — на пиксель больше подложки со всех сторон
        roundedRect(graphics, x - 1, y - 1, w + 2, h + 2, BORDER);
        roundedRect(graphics, x, y, w, h, BACKDROP);
        graphics.drawString(font, text, x + PAD_X, y + PAD_Y, TEXT, false);

        graphics.pose().popPose();
    }

    private static void roundedRect(GuiGraphics graphics, int x, int y, int w, int h, int color) {
        graphics.fill(x + RADIUS, y, x + w - RADIUS, y + h, color);          // основная часть
        graphics.fill(x, y + RADIUS, x + RADIUS, y + h - RADIUS, color);     // левый край
        graphics.fill(x + w - RADIUS, y + RADIUS, x + w, y + h - RADIUS, color); // правый край
    }
}
