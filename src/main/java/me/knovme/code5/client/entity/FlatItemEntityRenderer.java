package me.knovme.code5.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import me.knovme.code5.rarity.ItemRarity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Выброшенные предметы лежат на земле плашмя (как в Item Physic), а не висят и
 * крутятся в воздухе. Над предметом стоит светящийся столб цвета редкости.
 *
 * Столб собран из трёх слоёв, и это осознанно: плоские скрещенные плоскости
 * выдают себя с любого ракурса, поэтому здесь настоящая геометрия вращения.
 *   • пятно света на земле — свет должен куда-то проливаться;
 *   • сужающийся кверху конус — тело столба;
 *   • второй конус пошире и потусклее — ореол.
 */
public class FlatItemEntityRenderer extends EntityRenderer<ItemEntity> {

    /** На сколько предмет приподнят над землёй, чтобы не мерцал сквозь блок. */
    private static final float GROUND_OFFSET = 0.055F;

    /** Насколько столб приподнят над хитбоксом предмета. */
    private static final float BEAM_LIFT = 0.04F;

    private static final float BEAM_HEIGHT = 1.45F;
    private static final float CORE_RADIUS = 0.085F;
    private static final float HALO_RADIUS = 0.20F;
    /** Во сколько раз столб сужается кверху. */
    private static final float TAPER = 0.35F;
    private static final int SEGMENTS = 14;

    private static final float POOL_RADIUS = 0.46F;
    /** Дырка в центре пятна: под ней лежит предмет, засвечивать его нельзя. */
    private static final float POOL_INNER = 0.20F;
    private static final int POOL_SEGMENTS = 18;

    /** Лежащий предмет крупнее ванильного — иначе сверху его попросту не найти. */
    private static final float FLAT_ITEM_SCALE = 1.7F;

    private final ItemRenderer itemRenderer;

    public FlatItemEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemRenderer = context.getItemRenderer();
        this.shadowRadius = 0.15F;
        this.shadowStrength = 0.75F;
    }

    @Override
    public ResourceLocation getTextureLocation(ItemEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }

    @Override
    public void render(ItemEntity entity, float entityYaw, float partialTick,
                       PoseStack pose, MultiBufferSource buffers, int light) {
        ItemStack stack = entity.getItem();
        if (stack.isEmpty()) {
            return;
        }

        // Предмет рисуем первым: луч аддитивный и должен ложиться поверх него,
        // а не наоборот.
        renderFlatItem(entity, stack, pose, buffers, light);
        renderRarityBeam(entity, partialTick, pose, buffers);

        super.render(entity, entityYaw, partialTick, pose, buffers, light);
    }

    /** Предмет лежит на земле: повёрнут "лицом вверх", без покачивания и кручения. */
    private void renderFlatItem(ItemEntity entity, ItemStack stack, PoseStack pose,
                                MultiBufferSource buffers, int light) {
        int seed = ItemEntityRenderer.getSeedForItemStack(stack);

        pose.pushPose();
        pose.translate(0.0F, GROUND_OFFSET, 0.0F);
        pose.scale(FLAT_ITEM_SCALE, FLAT_ITEM_SCALE, FLAT_ITEM_SCALE);

        pose.mulPose(Axis.XP.rotationDegrees(90.0F));
        // разворот у каждого предмета свой, но постоянный — иначе он бы дёргался
        pose.mulPose(Axis.ZP.rotationDegrees(stableYaw(entity)));

        // У модели есть собственный сдвиг для контекста GROUND (обычно вверх по Y).
        // После поворота на 90° он превращается в горизонтальный и уводит предмет
        // в сторону от его же хитбокса — поэтому гасим его здесь, уже в
        // повёрнутой системе координат.
        BakedModel model = itemRenderer.getModel(stack, entity.level(), null, seed);
        Vector3f offset = model.getTransforms().getTransform(ItemDisplayContext.GROUND).translation;
        pose.translate(-offset.x(), -offset.y(), -offset.z());

        itemRenderer.renderStatic(
                stack, ItemDisplayContext.GROUND,
                light, OverlayTexture.NO_OVERLAY,
                pose, buffers, entity.level(), seed
        );
        pose.popPose();
    }

    /**
     * Столб света цвета редкости. Тип рендера LIGHTNING — аддитивное свечение
     * без текстуры: столб именно светится, добавляя свет к тому, что за ним, а
     * не перекрывает мир полупрозрачной плёнкой.
     */
    private void renderRarityBeam(ItemEntity entity, float partialTick,
                                  PoseStack pose, MultiBufferSource buffers) {
        int color = ItemRarity.of(entity.getItem()).color();
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;

        // лёгкое дыхание; сдвиг по id — чтобы соседние предметы не мигали в такт
        float time = entity.level().getGameTime() + partialTick;
        float pulse = 0.85F + 0.15F * Mth.sin(time * 0.09F + entity.getId());

        // Гасим столб, когда смотрим вдоль него (сверху или снизу): аддитивное
        // свечение накапливается по всей длине и перекрывает сам предмет.
        // Луч, наблюдаемый с торца, и должен исчезать — как любой столб света.
        pulse *= axisFade(entity);
        if (pulse <= 0.01F) {
            return;
        }

        float base = entity.getBbHeight() + BEAM_LIFT;

        VertexConsumer vc = buffers.getBuffer(RenderType.LIGHTNING);
        pose.pushPose();
        Matrix4f m = pose.last().pose();

        // свет проливается на землю под предметом
        pool(vc, m, GROUND_OFFSET * 0.5F, POOL_INNER, POOL_RADIUS, r, g, b, (int) (70 * pulse));

        // тело столба и ореол вокруг него
        cone(vc, m, CORE_RADIUS, base, BEAM_HEIGHT, r, g, b, (int) (170 * pulse));
        cone(vc, m, HALO_RADIUS, base, BEAM_HEIGHT * 0.75F, r, g, b, (int) (55 * pulse));

        pose.popPose();
    }

    /**
     * Насколько столб виден под текущим углом обзора.
     *
     * Считаем вертикальность направления «камера → предмет»: смотрим сбоку —
     * единица, смотрим строго сверху или снизу — ноль. Так предмет никогда не
     * оказывается погребён под собственным лучом.
     */
    private float axisFade(ItemEntity entity) {
        Vec3 camera = this.entityRenderDispatcher.camera.getPosition();
        Vec3 toEntity = entity.position().subtract(camera);

        double length = toEntity.length();
        if (length < 1.0E-4) {
            return 0.0F;
        }
        double verticality = Math.abs(toEntity.y / length);   // 1 — точно вдоль луча

        // до 55° от горизонта столб виден полностью, дальше плавно гаснет
        float fade = (float) ((1.0 - verticality) / (1.0 - Math.cos(Math.toRadians(35.0))));
        return Mth.clamp(fade, 0.0F, 1.0F);
    }

    /**
     * Сужающийся кверху конус вращения. Низ яркий, верх полностью прозрачный —
     * столб растворяется в воздухе, а не обрывается ровным краем.
     *
     * Каждая грань эмитится в обоих направлениях обхода: иначе отбраковка
     * задних граней съедала бы половину столба при обходе вокруг.
     */
    private static void cone(VertexConsumer vc, Matrix4f m, float radius, float base, float height,
                             int r, int g, int b, int alpha) {
        float top = base + height;
        float topRadius = radius * TAPER;

        for (int i = 0; i < SEGMENTS; i++) {
            double a0 = (i / (double) SEGMENTS) * Math.PI * 2.0;
            double a1 = ((i + 1) / (double) SEGMENTS) * Math.PI * 2.0;

            float x0 = (float) Math.cos(a0), z0 = (float) Math.sin(a0);
            float x1 = (float) Math.cos(a1), z1 = (float) Math.sin(a1);

            float bx0 = x0 * radius, bz0 = z0 * radius;
            float bx1 = x1 * radius, bz1 = z1 * radius;
            float tx0 = x0 * topRadius, tz0 = z0 * topRadius;
            float tx1 = x1 * topRadius, tz1 = z1 * topRadius;

            vc.addVertex(m, bx0, base, bz0).setColor(r, g, b, alpha);
            vc.addVertex(m, bx1, base, bz1).setColor(r, g, b, alpha);
            vc.addVertex(m, tx1, top, tz1).setColor(r, g, b, 0);
            vc.addVertex(m, tx0, top, tz0).setColor(r, g, b, 0);

            vc.addVertex(m, tx0, top, tz0).setColor(r, g, b, 0);
            vc.addVertex(m, tx1, top, tz1).setColor(r, g, b, 0);
            vc.addVertex(m, bx1, base, bz1).setColor(r, g, b, alpha);
            vc.addVertex(m, bx0, base, bz0).setColor(r, g, b, alpha);
        }
    }

    /**
     * Свет на земле — кольцом, а не сплошным диском.
     *
     * В центре дырка: там лежит сам предмет, и аддитивный свет поверх него
     * забеливал бы его при взгляде сверху. Так свечение обрамляет находку,
     * а не топит её.
     */
    private static void pool(VertexConsumer vc, Matrix4f m, float y, float inner, float outer,
                             int r, int g, int b, int alpha) {
        for (int i = 0; i < POOL_SEGMENTS; i++) {
            double a0 = (i / (double) POOL_SEGMENTS) * Math.PI * 2.0;
            double a1 = ((i + 1) / (double) POOL_SEGMENTS) * Math.PI * 2.0;

            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);

            float ix0 = c0 * inner, iz0 = s0 * inner;
            float ix1 = c1 * inner, iz1 = s1 * inner;
            float ox0 = c0 * outer, oz0 = s0 * outer;
            float ox1 = c1 * outer, oz1 = s1 * outer;

            vc.addVertex(m, ix0, y, iz0).setColor(r, g, b, alpha);
            vc.addVertex(m, ix1, y, iz1).setColor(r, g, b, alpha);
            vc.addVertex(m, ox1, y, oz1).setColor(r, g, b, 0);
            vc.addVertex(m, ox0, y, oz0).setColor(r, g, b, 0);

            vc.addVertex(m, ox0, y, oz0).setColor(r, g, b, 0);
            vc.addVertex(m, ox1, y, oz1).setColor(r, g, b, 0);
            vc.addVertex(m, ix1, y, iz1).setColor(r, g, b, alpha);
            vc.addVertex(m, ix0, y, iz0).setColor(r, g, b, alpha);
        }
    }

    /**
     * Постоянный для конкретного предмета угол поворота: берём из id сущности,
     * поэтому лут не крутится и не прыгает между кадрами, но лежит по-разному.
     */
    private static float stableYaw(ItemEntity entity) {
        return (entity.getId() * 37 % 360);
    }
}
