package me.knovme.code5.client.hud;

import me.knovme.code5.Code5;
import net.minecraft.resources.ResourceLocation;

/**
 * Идентификаторы текстур HUD и размеры.
 *
 * Заливки (hp/mana_fill) выровнены с рамкой на одном холсте, поэтому рисуются в
 * том же прямоугольнике, что и рамка — без отдельных отступов.
 */
public final class HudTextures {

    private HudTextures() {
    }

    private static ResourceLocation tex(String name) {
        return ResourceLocation.fromNamespaceAndPath(Code5.MOD_ID, "textures/hud/" + name + ".png");
    }

    public static final ResourceLocation FRAME = tex("frame");
    public static final ResourceLocation HP_FILL = tex("hp_fill");
    public static final ResourceLocation MANA_FILL = tex("mana_fill");

    // Нативный размер файлов.
    public static final int TEX_W = 70;
    public static final int TEX_H = 18;

    // Размер отрисовки в логических пикселях (пропорция ~70:18 сохранена).
    public static final int BAR_W = 60;
    public static final int BAR_H = 15;

    // Стамина: узкая вертикальная полоска в стиле рамки слотов хотбара.
    public static final ResourceLocation STAMINA_FRAME = tex("stamina_frame");
    public static final ResourceLocation STAMINA_FILL = tex("stamina_fill");

    public static final int STAMINA_TEX_W = 12;
    public static final int STAMINA_TEX_H = 71;

    public static final int STAMINA_BAR_W = 12;
    // Высота задаётся в StatsHudLayer динамически (от верха HP-полоски до низа слота 1).
}
