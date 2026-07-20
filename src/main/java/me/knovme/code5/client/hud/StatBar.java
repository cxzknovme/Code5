package me.knovme.code5.client.hud;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Рисует одну полоску: сначала рамку с тёмным фоном (всегда целиком), затем
 * поверх — градиент-заливку, обрезанную слева по проценту.
 *
 * Заливка выровнена с рамкой на одном холсте, поэтому рисуется в том же
 * прямоугольнике. Убыль HP: показываем левую часть заливки, справа проступает
 * тёмный фон рамки.
 */
public final class StatBar {

    private StatBar() {
    }

    /**
     * @param graphics контекст отрисовки
     * @param fill     текстура заливки (hp_fill / mana_fill)
     * @param x, y     левый верхний угол полоски
     * @param fraction заполнение 0.0..1.0
     */
    public static void render(GuiGraphics graphics, ResourceLocation fill, int x, int y, float fraction) {
        fraction = Mth.clamp(fraction, 0.0F, 1.0F);

        // 1) Рамка с фоном — целиком.
        graphics.blit(HudTextures.FRAME, x, y, HudTextures.BAR_W, HudTextures.BAR_H,
                0.0F, 0.0F, HudTextures.TEX_W, HudTextures.TEX_H, HudTextures.TEX_W, HudTextures.TEX_H);

        // 2) Градиент поверх, обрезка слева по проценту.
        if (fraction > 0.0F) {
            int screenW = Math.round(HudTextures.BAR_W * fraction);
            int texW = Math.round(HudTextures.TEX_W * fraction);
            if (screenW > 0 && texW > 0) {
                graphics.blit(fill, x, y, screenW, HudTextures.BAR_H,
                        0.0F, 0.0F, texW, HudTextures.TEX_H, HudTextures.TEX_W, HudTextures.TEX_H);
            }
        }
    }

    /**
     * Вертикальная полоска (стамина): рамка со своим фоном рисуется целиком,
     * заливка обрезается СВЕРХУ по проценту — заполнение остаётся видно снизу,
     * опустошение "стекает" сверху вниз.
     *
     * @param frame  текстура рамки (свой фон уже внутри)
     * @param fill   текстура заливки
     * @param x, y   левый верхний угол полоски
     * @param w, h   размер отрисовки на экране
     * @param texW, texH нативный размер обеих текстур
     */
    public static void renderVertical(GuiGraphics graphics, ResourceLocation frame, ResourceLocation fill,
                                      int x, int y, int w, int h, int texW, int texH, float fraction) {
        fraction = Mth.clamp(fraction, 0.0F, 1.0F);

        graphics.blit(frame, x, y, w, h, 0.0F, 0.0F, texW, texH, texW, texH);

        if (fraction > 0.0F) {
            int screenH = Math.round(h * fraction);
            int texCropH = Math.round(texH * fraction);
            if (screenH > 0 && texCropH > 0) {
                graphics.blit(fill, x, y + h - screenH, w, screenH,
                        0.0F, (float) (texH - texCropH), texW, texCropH, texW, texH);
            }
        }
    }
}
