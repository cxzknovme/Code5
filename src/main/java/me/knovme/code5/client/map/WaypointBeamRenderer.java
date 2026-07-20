package me.knovme.code5.client.map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import me.knovme.code5.Code5;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Столб света над каждым вейпоинтом — чтобы метку было видно прямо в мире и
 * можно было идти на неё, не открывая карту.
 *
 * Рисуется на стадии AFTER_TRANSLUCENT_BLOCKS типом рендера LIGHTNING: свет
 * аддитивный, без текстуры, добавляется к тому, что за ним. Геометрия — тот же
 * приём, что и у луча над выброшенным предметом: узкая грань эмитится в обе
 * стороны обхода, иначе отбраковка задних граней съедала бы половину столба.
 */
@EventBusSubscriber(modid = Code5.MOD_ID, value = Dist.CLIENT)
public final class WaypointBeamRenderer {

    private static final float RADIUS = 0.12F;
    private static final int SIDES = 6;
    /** Насколько столб поднимается над точкой метки. */
    private static final float HEIGHT = 48.0F;
    private static final int BASE_ALPHA = 200;

    private WaypointBeamRenderer() {
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) {
            return;
        }
        List<Waypoint> waypoints = WaypointStore.forDimension(level.dimension().location().toString());
        if (waypoints.isEmpty()) {
            return;
        }

        Vec3 cam = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buffers.getBuffer(RenderType.LIGHTNING);

        for (Waypoint wp : waypoints) {
            int color = wp.color();
            int r = (color >> 16) & 0xFF;
            int g = (color >> 8) & 0xFF;
            int b = color & 0xFF;

            pose.pushPose();
            pose.translate(wp.x() + 0.5 - cam.x, wp.y() - cam.y, wp.z() + 0.5 - cam.z);
            beam(vc, pose.last().pose(), r, g, b);
            pose.popPose();
        }

        buffers.endBatch(RenderType.LIGHTNING);
    }

    /** Узкий столб: низ яркий, верх полностью прозрачный — свет растворяется в воздухе. */
    private static void beam(VertexConsumer vc, Matrix4f m, int r, int g, int b) {
        for (int i = 0; i < SIDES; i++) {
            double a0 = (i / (double) SIDES) * Math.PI * 2.0;
            double a1 = ((i + 1) / (double) SIDES) * Math.PI * 2.0;

            float x0 = (float) Math.cos(a0) * RADIUS;
            float z0 = (float) Math.sin(a0) * RADIUS;
            float x1 = (float) Math.cos(a1) * RADIUS;
            float z1 = (float) Math.sin(a1) * RADIUS;

            emitQuad(vc, m, x0, z0, x1, z1, r, g, b);
            emitQuad(vc, m, x1, z1, x0, z0, r, g, b);   // обратный обход — вторая сторона
        }
    }

    private static void emitQuad(VertexConsumer vc, Matrix4f m, float x0, float z0, float x1, float z1,
                                 int r, int g, int b) {
        vc.addVertex(m, x0, 0.0F, z0).setColor(r, g, b, BASE_ALPHA);
        vc.addVertex(m, x1, 0.0F, z1).setColor(r, g, b, BASE_ALPHA);
        vc.addVertex(m, x1, HEIGHT, z1).setColor(r, g, b, 0);
        vc.addVertex(m, x0, HEIGHT, z0).setColor(r, g, b, 0);
    }
}
