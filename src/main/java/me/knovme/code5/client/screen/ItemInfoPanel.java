package me.knovme.code5.client.screen;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import me.knovme.code5.rarity.ItemRarity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Панель информации о предмете — встаёт справа от модели игрока и показывает
 * название, редкость и характеристики наведённого предмета.
 *
 * Рамка берётся по редкости и рисуется 9-slice, поэтому панель растягивается
 * под фактический размер текста, а не наоборот.
 */
public final class ItemInfoPanel {

    private static final int WIDTH = 150;
    private static final int PADDING = 12;
    private static final int LINE = 11;
    private static final int BACKDROP = 0xE60D0B12;

    /** Высота площадки под вращающуюся модель — с запасом на длинные модели вроде катаны. */
    private static final int PREVIEW_H = 74;
    /** Базовый масштаб — тот, при котором обычные предметы смотрелись правильно. */
    private static final float PREVIEW_SCALE = 30.0F;
    /** Радиус типичной модели предмета. Всё, что крупнее, ужимаем. */
    private static final float REFERENCE_RADIUS = 0.72F;

    /** Габариты моделей считаются один раз на предмет — это перебор вершин. */
    private static final Map<Item, Float> RADIUS_CACHE = new HashMap<>();
    /** Полный оборот за столько миллисекунд. */
    private static final float SPIN_PERIOD = 4500.0F;
    /** Наклон вперёд — без него модель читается плоско. */
    private static final float TILT = -18.0F;

    private ItemInfoPanel() {
    }

    /**
     * @param x, y левый верхний угол панели
     * @return высота отрисованной панели
     */
    public static int render(GuiGraphics graphics, Font font, ItemStack stack, Player player, int x, int y) {
        if (stack.isEmpty()) {
            return 0;
        }

        ItemRarity rarity = ItemRarity.of(stack);
        List<String> stats = collectStats(stack, player, font);

        int textW = WIDTH - PADDING * 2;
        List<net.minecraft.util.FormattedCharSequence> nameLines =
                font.split(stack.getHoverName(), textW);

        int height = PADDING
                + PREVIEW_H                         // вращающаяся модель
                + nameLines.size() * LINE          // название
                + LINE                              // редкость
                + (stats.isEmpty() ? 0 : 4 + stats.size() * LINE)
                + PADDING;

        // подложка + рамка редкости
        graphics.fill(x + 3, y + 3, x + WIDTH - 3, y + height - 3, BACKDROP);
        NineSliceFrame.render(graphics, rarity.frame(),
                ItemRarity.FRAME_TEX_SIZE, ItemRarity.FRAME_TEX_SIZE, ItemRarity.FRAME_CORNER,
                x, y, WIDTH, height, ItemRarity.FRAME_CORNER);

        renderSpinningItem(graphics, stack, x + WIDTH / 2, y + PADDING + PREVIEW_H / 2);

        int ty = y + PADDING + PREVIEW_H;

        // название — цветом редкости
        for (var line : nameLines) {
            graphics.drawString(font, line, x + PADDING, ty, rarity.color(), false);
            ty += LINE;
        }

        // сама редкость
        graphics.drawString(font, Component.literal(rarity.displayName()),
                x + PADDING, ty, rarity.color(), false);
        ty += LINE;

        if (!stats.isEmpty()) {
            ty += 4;
            for (String s : stats) {
                graphics.drawString(font, Component.literal(s), x + PADDING, ty, 0xFFBFC6D4, false);
                ty += LINE;
            }
        }

        return height;
    }

    /**
     * Настоящая 3D-модель предмета (или блока), медленно вращающаяся вокруг
     * своей оси.
     *
     * Обычный {@code renderItem} рисует плоскую иконку из GUI-контекста, поэтому
     * здесь модель строится вручную: своя матрица, контекст FIXED (в нём предмет
     * подан "как экспонат"), объёмное освещение и слив буфера сразу после
     * отрисовки — иначе модель провалится под нарисованные позже элементы.
     */
    private static void renderSpinningItem(GuiGraphics graphics, ItemStack stack, int centerX, int centerY) {
        Minecraft client = Minecraft.getInstance();

        float angle = (System.currentTimeMillis() % (long) SPIN_PERIOD) / SPIN_PERIOD * 360.0F;

        // Обычные предметы рисуем базовым масштабом — он и так выглядел верно.
        // Ужимаем только то, что крупнее типичной модели (наше оружие),
        // ровно во столько раз, во сколько оно её превышает.
        float radius = modelRadius(client, stack);
        float scale = PREVIEW_SCALE * Math.min(1.0F, REFERENCE_RADIUS / radius);

        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(centerX, centerY, 150.0F);
        // ось Y в интерфейсе смотрит вниз — переворачиваем, иначе модель вверх ногами
        pose.scale(scale, -scale, scale);
        pose.mulPose(Axis.XP.rotationDegrees(TILT));
        pose.mulPose(Axis.YP.rotationDegrees(angle));

        MultiBufferSource.BufferSource buffers = graphics.bufferSource();
        Lighting.setupFor3DItems();

        client.getItemRenderer().renderStatic(
                stack, ItemDisplayContext.FIXED,
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                pose, buffers, client.level, 0
        );

        buffers.endBatch();
        // возвращаем плоское освещение — дальше интерфейс рисует обычные элементы
        Lighting.setupForFlatItems();
        pose.popPose();
    }

    /**
     * Радиус описанной сферы модели относительно её центра.
     *
     * Берём именно сферу, а не габаритный ящик: модель вращается, и при
     * произвольном угле в кадр попадает диагональ. По сфере предмет гарантированно
     * не вылезет за площадку ни в одном положении.
     *
     * Результат кэшируется — это перебор всех вершин, а рисуем мы каждый кадр.
     */
    private static float modelRadius(Minecraft client, ItemStack stack) {
        return RADIUS_CACHE.computeIfAbsent(stack.getItem(), item -> {
            BakedModel model = client.getItemRenderer().getModel(stack, client.level, null, 0);
            RandomSource random = RandomSource.create(42L);

            List<BakedQuad> quads = new ArrayList<>(model.getQuads(null, null, random));
            for (Direction direction : Direction.values()) {
                quads.addAll(model.getQuads(null, direction, random));
            }

            float maxSq = 0.0F;
            for (BakedQuad quad : quads) {
                int[] data = quad.getVertices();
                int stride = data.length / 4;   // 4 вершины на грань
                for (int v = 0; v < 4; v++) {
                    float dx = Float.intBitsToFloat(data[v * stride]) - 0.5F;
                    float dy = Float.intBitsToFloat(data[v * stride + 1]) - 0.5F;
                    float dz = Float.intBitsToFloat(data[v * stride + 2]) - 0.5F;
                    maxSq = Math.max(maxSq, dx * dx + dy * dy + dz * dz);
                }
            }
            // пустая модель или предмет-иконка — берём половину блока
            float radius = maxSq > 0.0F ? (float) Math.sqrt(maxSq) : 0.5F;
            return Math.max(radius, 0.35F);
        });
    }

    /**
     * Характеристики из обычной подсказки предмета (урон, скорость и прочее,
     * что дают модификаторы атрибутов). Название и редкость мы уже нарисовали
     * сами, поэтому первую строку подсказки пропускаем.
     */
    private static List<String> collectStats(ItemStack stack, Player player, Font font) {
        List<String> out = new ArrayList<>();
        try {
            List<Component> tooltip = stack.getTooltipLines(
                    net.minecraft.world.item.Item.TooltipContext.EMPTY, player, TooltipFlag.NORMAL);
            for (int i = 1; i < tooltip.size(); i++) {
                String s = tooltip.get(i).getString().trim();
                if (!s.isEmpty()) {
                    out.add(s);
                }
            }
        } catch (Exception ignored) {
            // подсказка может быть недоступна — панель всё равно покажет имя и редкость
        }
        return out;
    }
}
