package me.knovme.code5.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * Отрисовка декоративной рамки методом 9-slice: угловые блоки (с ромбами-
 * орнаментами) рисуются без искажений в исходном размере, рёбра растягиваются
 * только вдоль своей оси, центр не рисуется — сквозь него виден остальной
 * контент экрана.
 *
 * Все координаты и размеры — уже в экранных (масштабированных) пикселях;
 * вызывающий код сам решает, как получить {@code corner} для текущего scale.
 */
public final class NineSliceFrame {

    private NineSliceFrame() {
    }

    public static void render(GuiGraphics graphics, ResourceLocation texture, int textureW, int textureH, int nativeCorner,
                              int x, int y, int width, int height, int corner) {
        int edgeSrcW = textureW - nativeCorner * 2;
        int edgeSrcH = textureH - nativeCorner * 2;

        // Углы.
        drawRegion(graphics, texture, x, y, corner, corner, 0, 0, nativeCorner, nativeCorner, textureW, textureH);
        drawRegion(graphics, texture, x + width - corner, y, corner, corner, textureW - nativeCorner, 0, nativeCorner, nativeCorner, textureW, textureH);
        drawRegion(graphics, texture, x, y + height - corner, corner, corner, 0, textureH - nativeCorner, nativeCorner, nativeCorner, textureW, textureH);
        drawRegion(graphics, texture, x + width - corner, y + height - corner, corner, corner, textureW - nativeCorner, textureH - nativeCorner, nativeCorner, nativeCorner, textureW, textureH);

        // Верх/низ — растянуты по горизонтали.
        drawRegion(graphics, texture, x + corner, y, width - corner * 2, corner, nativeCorner, 0, edgeSrcW, nativeCorner, textureW, textureH);
        drawRegion(graphics, texture, x + corner, y + height - corner, width - corner * 2, corner, nativeCorner, textureH - nativeCorner, edgeSrcW, nativeCorner, textureW, textureH);

        // Лево/право — растянуты по вертикали.
        drawRegion(graphics, texture, x, y + corner, corner, height - corner * 2, 0, nativeCorner, nativeCorner, edgeSrcH, textureW, textureH);
        drawRegion(graphics, texture, x + width - corner, y + corner, corner, height - corner * 2, textureW - nativeCorner, nativeCorner, nativeCorner, edgeSrcH, textureW, textureH);
    }

    private static void drawRegion(GuiGraphics graphics, ResourceLocation texture, int x, int y, int w, int h,
                                   int u, int v, int regionW, int regionH, int texW, int texH) {
        if (w <= 0 || h <= 0) {
            return;
        }
        graphics.blit(texture, x, y, w, h, (float) u, (float) v, regionW, regionH, texW, texH);
    }
}
