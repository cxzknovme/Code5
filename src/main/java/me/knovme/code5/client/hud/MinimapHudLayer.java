package me.knovme.code5.client.hud;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.math.Axis;
import java.util.List;
import me.knovme.code5.Code5;
import me.knovme.code5.client.map.Waypoint;
import me.knovme.code5.client.map.WaypointStore;
import me.knovme.code5.client.map.WorldMapData;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Круглая миникарта в правом верхнем углу, в золотой рамке под стиль слотов.
 *
 * Карта строится в маленькую динамическую текстуру: вокруг игрока сэмплируются
 * те же тайлы {@link WorldMapData}, что и на большой карте. Пиксели за пределами
 * круга делаются прозрачными — а поверх ложится кольцевая рамка, чьё отверстие
 * ровно совпадает с этим кругом (обе текстуры 128×128 и рисуются в один и тот же
 * прямоугольник, поэтому подгонять ничего не нужно).
 *
 * Ориентация — севером вверх, как на большой карте; поворачивается только
 * стрелка игрока.
 */
public final class MinimapHudLayer implements LayeredDraw.Layer {

    /** Нативный размер текстуры карты; совпадает с рамкой. */
    private static final int TEX = 128;
    private static final float CENTER = (TEX - 1) / 2.0F;
    /** Радиус видимого круга — равен отверстию рамки. */
    private static final int INNER_R = 52;
    /** Блоков на пиксель текстуры: чем меньше, тем ближе зум. */
    private static final double BLOCKS_PER_PIXEL = 0.5;

    /** Размер миникарты на экране и отступ от угла. */
    private static final int DIAMETER = 100;
    private static final int MARGIN = 8;

    private static final int UNEXPLORED_ABGR = 0xFF10090B;   // тёмный фон под неразведанным
    private static final int TEXT_DIM = 0xFF9A8A6E;

    private static final ResourceLocation MAP_TEX_ID =
            ResourceLocation.fromNamespaceAndPath(Code5.MOD_ID, "minimap_dynamic");
    private static final ResourceLocation FRAME =
            ResourceLocation.fromNamespaceAndPath(Code5.MOD_ID, "textures/hud/minimap_frame.png");

    private DynamicTexture texture;

    @Override
    public void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui || player.isSpectator()) {
            return;
        }
        // F3 выводит системный текст в правый верх — миникарта бы его перекрыла.
        if (mc.getDebugOverlay().showDebugScreen()) {
            return;
        }

        ensureTexture();
        rebuild(player);

        int x = graphics.guiWidth() - MARGIN - DIAMETER;
        int y = MARGIN;

        graphics.blit(MAP_TEX_ID, x, y, DIAMETER, DIAMETER, 0.0F, 0.0F, TEX, TEX, TEX, TEX);
        drawWaypoints(graphics, player, x, y);
        graphics.blit(FRAME, x, y, DIAMETER, DIAMETER, 0.0F, 0.0F, TEX, TEX, TEX, TEX);
        drawPlayerArrow(graphics, player, x + DIAMETER / 2, y + DIAMETER / 2);

        String coords = String.format("%d  %d", Mth.floor(player.getX()), Mth.floor(player.getZ()));
        graphics.drawString(mc.font, coords,
                x + (DIAMETER - mc.font.width(coords)) / 2, y + DIAMETER + 2, TEXT_DIM, true);
    }

    private void ensureTexture() {
        if (texture == null) {
            texture = new DynamicTexture(TEX, TEX, false);
            Minecraft.getInstance().getTextureManager().register(MAP_TEX_ID, texture);
        }
    }

    /** Пересобирает круг карты вокруг игрока. Дёшево (128²), поэтому каждый кадр. */
    private void rebuild(LocalPlayer player) {
        NativeImage image = texture.getPixels();
        if (image == null) {
            return;
        }
        double px = player.getX();
        double pz = player.getZ();
        double innerSq = (double) INNER_R * INNER_R;

        for (int ty = 0; ty < TEX; ty++) {
            double dy = ty - CENTER;
            for (int tx = 0; tx < TEX; tx++) {
                double dx = tx - CENTER;
                if (dx * dx + dy * dy > innerSq) {
                    image.setPixelRGBA(tx, ty, 0);   // вне круга — прозрачно
                    continue;
                }
                int wx = Mth.floor(px + dx * BLOCKS_PER_PIXEL);
                int wz = Mth.floor(pz + dy * BLOCKS_PER_PIXEL);
                int[] tile = WorldMapData.tileAt(wx >> 4, wz >> 4);
                image.setPixelRGBA(tx, ty,
                        tile == null ? UNEXPLORED_ABGR : tile[(wz & 15) * WorldMapData.CHUNK + (wx & 15)]);
            }
        }
        texture.upload();
    }

    /** Метки текущего измерения; за краем круга прижимаются к нему стрелкой направления. */
    private void drawWaypoints(GuiGraphics graphics, LocalPlayer player, int x, int y) {
        List<Waypoint> waypoints = WaypointStore.forDimension(player.level().dimension().location().toString());
        if (waypoints.isEmpty()) {
            return;
        }
        double cx = x + DIAMETER / 2.0;
        double cy = y + DIAMETER / 2.0;
        double innerScreenR = DIAMETER * INNER_R / (double) TEX;
        double rangeBlocks = INNER_R * BLOCKS_PER_PIXEL;
        double pxPerBlock = innerScreenR / rangeBlocks;

        for (Waypoint wp : waypoints) {
            double ox = (wp.x() + 0.5 - player.getX()) * pxPerBlock;
            double oy = (wp.z() + 0.5 - player.getZ()) * pxPerBlock;
            double dist = Math.hypot(ox, oy);
            if (dist > innerScreenR) {
                double k = innerScreenR / dist;   // прижать к краю круга
                ox *= k;
                oy *= k;
            }
            int mx = (int) Math.round(cx + ox);
            int my = (int) Math.round(cy + oy);
            graphics.fill(mx - 2, my - 2, mx + 2, my + 2, 0xFF1A1008);
            graphics.fill(mx - 1, my - 1, mx + 1, my + 1, wp.color());
        }
    }

    private void drawPlayerArrow(GuiGraphics graphics, LocalPlayer player, int cx, int cy) {
        graphics.pose().pushPose();
        graphics.pose().translate(cx, cy, 0.0F);
        graphics.pose().mulPose(Axis.ZP.rotationDegrees(player.getYRot() + 180.0F));
        arrow(graphics, 4, 0xFF1A1008);
        arrow(graphics, 2, 0xFFF2D9A6);
        graphics.pose().popPose();
    }

    /** Треугольник остриём вверх из горизонтальных строк. */
    private static void arrow(GuiGraphics graphics, int half, int color) {
        int height = half * 2;
        for (int i = 0; i < height; i++) {
            int w = Math.max(1, half * i / height);
            graphics.fill(-w, -half + i, w + 1, -half + i + 1, color);
        }
    }
}
