package com.neighborsbear.caughtoncamera.client;

import com.neighborsbear.caughtoncamera.CaughtOnCamera;
import com.neighborsbear.caughtoncamera.SightingPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** 셔터가 눌린 그 화면의 행렬로 무엇이 실제로 보였는지 가려낸다. 확대와 화면 비율이 그대로 반영된다. */
@EventBusSubscriber(modid = CaughtOnCamera.ID, value = Dist.CLIENT)
public final class Viewfinder {
    /** 화면 높이의 이 비율보다 작게 찍힌 것은 알아볼 수 없으니 적지 않는다 */
    private static final float MIN_HEIGHT = 0.015F;
    private static final int COLUMNS = 13, ROWS = 9;
    private static final double REACH = 192;

    /** 월드 좌표에서 카메라 자리를 뺀 값을 화면 자리로 옮긴다 */
    private static Matrix4f view = new Matrix4f();
    private static Vec3 eye = Vec3.ZERO;

    private Viewfinder() {}

    @SubscribeEvent
    static void rendered(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        view = new Matrix4f(event.getProjectionMatrix()).mul(event.getModelViewMatrix());
        eye = event.getCamera().getPosition();
    }

    public static void shutter(UUID photo) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        PacketDistributor.sendToServer(new SightingPayload(photo, entities(mc), points(mc)));
    }

    private static List<Integer> entities(Minecraft mc) {
        record Seen(int id, float height) {}
        List<Seen> seen = new ArrayList<>();
        var frustum = mc.levelRenderer.getFrustum();
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity) || entity == mc.player || entity.isInvisibleTo(mc.player)
                    || !mc.getEntityRenderDispatcher().shouldRender(entity, frustum, eye.x, eye.y, eye.z)) continue;
            float height = visibleHeight(mc, entity);
            if (height >= MIN_HEIGHT) seen.add(new Seen(entity.getId(), height));
        }
        return seen.stream().sorted(Comparator.comparingDouble(Seen::height).reversed()).limit(SightingPayload.MAX_ENTITIES).map(Seen::id).toList();
    }

    /** 화면에서 차지한 높이 비율. 화면 밖이거나 가려졌으면 0 */
    private static float visibleHeight(Minecraft mc, Entity entity) {
        AABB box = entity.getBoundingBox();
        Vec3 center = box.getCenter();
        Vec3 away = center.subtract(eye);
        // 보는 방향의 옆으로 몸 너비만큼 벌려 아홉 점을 본다
        Vec3 side = new Vec3(-away.z, 0, away.x).normalize().scale(box.getXsize() * 0.4);
        int visible = 0;
        for (double up : new double[]{0.1, 0.5, 0.9}) {
            for (int across = -1; across <= 1; across++) {
                Vec3 point = new Vec3(center.x, box.minY + box.getYsize() * up, center.z).add(side.scale(across));
                if (inPicture(point) && !blocked(mc.level, point, mc)) visible++;
            }
        }
        if (visible < 2) return 0;
        Vector4f bottom = project(new Vec3(center.x, box.minY, center.z)), top = project(new Vec3(center.x, box.maxY, center.z));
        // 아주 가까워 위나 아래가 카메라 뒤로 넘어가면 화면을 가득 채운 것이다
        if (bottom.w <= 0 || top.w <= 0) return 1;
        double dx = top.x / top.w - bottom.x / bottom.w, dy = top.y / top.w - bottom.y / bottom.w;
        // 바로 위나 아래에서 찍으면 키가 0에 가깝게 보이므로 너비로도 잰다
        double wide = box.getXsize() / Math.max(0.1, away.length()) * scale();
        return (float) (Math.max(Math.hypot(dx, dy), wide) / 2);
    }

    /** 거리 1에서 길이 1이 화면 좌표로 얼마인지 */
    private static double scale() {
        return new Vector3f(view.m01(), view.m11(), view.m21()).length();
    }

    private static Vector4f project(Vec3 point) {
        return view.transform(new Vector4f((float) (point.x - eye.x), (float) (point.y - eye.y), (float) (point.z - eye.z), 1));
    }

    private static boolean inPicture(Vec3 point) {
        Vector4f p = project(point);
        return p.w > 0 && Math.abs(p.x) < p.w && Math.abs(p.y) < p.w;
    }

    private static boolean blocked(Level level, Vec3 point, Minecraft mc) {
        return level.clip(new ClipContext(eye, point, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player)).getType() != HitResult.Type.MISS;
    }

    private static List<BlockPos> points(Minecraft mc) {
        Matrix4f back = new Matrix4f(view).invert();
        // 물속에서 찍으면 물이 아니라 그 너머를 본다
        var fluid = mc.level.getFluidState(BlockPos.containing(eye)).isEmpty() ? ClipContext.Fluid.ANY : ClipContext.Fluid.NONE;
        List<BlockPos> points = new ArrayList<>();
        for (int row = 0; row < ROWS; row++) {
            for (int column = 0; column < COLUMNS; column++) {
                float x = (column + 0.5F) / COLUMNS * 2 - 1, y = (row + 0.5F) / ROWS * 2 - 1;
                Vector3f near = back.transformProject(new Vector3f(x, y, -1)), far = back.transformProject(new Vector3f(x, y, 0.9F));
                Vec3 direction = new Vec3(far.sub(near)).normalize();
                var hit = mc.level.clip(new ClipContext(eye, eye.add(direction.scale(REACH)), ClipContext.Block.VISUAL, fluid, mc.player));
                if (hit.getType() == HitResult.Type.BLOCK) points.add(hit.getBlockPos());
            }
        }
        return points;
    }
}
