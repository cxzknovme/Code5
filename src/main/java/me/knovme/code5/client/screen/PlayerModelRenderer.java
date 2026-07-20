package me.knovme.code5.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.player.Player;

/**
 * Рисует 3D-модель игрока, которая поворачивается за курсором мыши.
 */
public final class PlayerModelRenderer {

    private static final int BASE_MODEL_SIZE = 95;  // масштаб модели при scale=1.0
    private static final int SIDE_MARGIN = 6;       // отступ модели от краёв области при scale=1.0

    private PlayerModelRenderer() {
    }

    /**
     * @param areaLeft, areaTop, areaWidth, areaHeight область экрана (уже отмасштабированная), в которую вписывается модель
     * @param scale    во сколько раз область отличается от нативного размера — масштабирует и модель, и отступы
     * @return нижняя граница отрисованной области
     */
    public static int render(GuiGraphics graphics, int areaLeft, int areaTop, int areaWidth, int areaHeight,
                             int mouseX, int mouseY, float scale) {
        Player player = Minecraft.getInstance().player;
        int bottom = areaTop + areaHeight;
        if (player == null) {
            return bottom;
        }

        int centerX = areaLeft + areaWidth / 2;
        int sideMargin = Math.round(SIDE_MARGIN * scale);
        int halfWidth = areaWidth / 2 - sideMargin;
        int modelSize = Math.round(BASE_MODEL_SIZE * scale);

        InventoryScreen.renderEntityInInventoryFollowsMouse(
                graphics,
                centerX - halfWidth, areaTop, centerX + halfWidth, bottom,
                modelSize, 0.0625F,
                (float) mouseX, (float) mouseY,
                player
        );
        return bottom;
    }
}
