package me.knovme.code5.client.hud;

import me.knovme.code5.client.ClientStats;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.world.entity.player.Player;

/**
 * Рисует полоски HP и маны над хотбаром, по бокам от центра, и узкую
 * вертикальную стамину слева от слота 1 — раскладка та же, что была раньше.
 */
public final class StatsHudLayer implements LayeredDraw.Layer {

    private static final int HOTBAR_HALF = 91;        // половина ширины хотбара (край слота 1 / слота 9)
    private static final int BOTTOM_MARGIN = 40;      // от низа экрана до верха полосок
    private static final int STAMINA_GAP = 4;         // зазор между стаминой и полоской HP
    private static final int HOTBAR_BOTTOM_INSET = 2; // видимый слот заканчивается на 2px выше низа текстуры

    @Override
    public void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft client = Minecraft.getInstance();
        Player player = client.player;

        if (player == null || client.options.hideGui || player.isSpectator()) {
            return;
        }

        int centerX = graphics.guiWidth() / 2;
        int y = graphics.guiHeight() - BOTTOM_MARGIN;
        int hpX = centerX - HOTBAR_HALF;                        // начало HP над слотом 1
        int manaX = centerX + HOTBAR_HALF - HudTextures.BAR_W;  // конец маны под слотом 9

        float maxHp = player.getMaxHealth();
        float hpFraction = maxHp <= 0 ? 0.0F : player.getHealth() / maxHp;

        StatBar.render(graphics, HudTextures.HP_FILL, hpX, y, hpFraction);
        StatBar.render(graphics, HudTextures.MANA_FILL, manaX, y, ClientStats.manaFraction());

        // Стамина: верх — на уровне верха полоски HP, низ — на уровне низа хотбара.
        int staminaX = hpX - STAMINA_GAP - HudTextures.STAMINA_BAR_W;
        int staminaHeight = graphics.guiHeight() - y - HOTBAR_BOTTOM_INSET;
        StatBar.renderVertical(
                graphics, HudTextures.STAMINA_FRAME, HudTextures.STAMINA_FILL,
                staminaX, y, HudTextures.STAMINA_BAR_W, staminaHeight,
                HudTextures.STAMINA_TEX_W, HudTextures.STAMINA_TEX_H,
                ClientStats.staminaFraction()
        );
    }
}
