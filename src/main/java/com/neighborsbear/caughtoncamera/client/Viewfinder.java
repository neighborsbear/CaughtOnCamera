package com.neighborsbear.caughtoncamera.client;

import com.neighborsbear.caughtoncamera.CaughtOnCamera;
import com.neighborsbear.caughtoncamera.SightingPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 셔터가 눌린 그 화면의 행렬로 무엇이 실제로 보였는지 가려낸다. 확대와 화면 비율이 그대로 반영된다. */
@EventBusSubscriber(modid = CaughtOnCamera.ID, value = Dist.CLIENT)
public final class Viewfinder {
    /** 화면 높이의 이 비율보다 작게 찍힌 것은 알아볼 수 없으니 적지 않는다 */
    private static final float MIN_HEIGHT = 0.015F;
    private static final int COLUMNS = 13, ROWS = 9;
    private static final double REACH = 192;
    private static final int CLOSE = 32, MAX_TRIES = 2000;
    /** 시야각이 기본값인 70도일 때의 {@link #scale} */
    private static final double NORMAL_SCALE = 1 / Math.tan(Math.toRadians(35));

    /** 월드 좌표에서 카메라 자리를 뺀 값을 화면 자리로 옮긴다 */
    private static Matrix4f view = new Matrix4f();
    private static Vec3 eye = Vec3.ZERO;

    /** 셔터 순간 화면에 보인 것. 사진 번호는 나중에 정해질 수 있어 따로 둔다. */
    public record Snapshot(List<Integer> entities, List<BlockPos> points, List<BlockPos> blocks) {
        public SightingPayload payload(UUID photo) {
            return new SightingPayload(photo, entities, points, blocks);
        }
    }

    private Viewfinder() {}

    @SubscribeEvent
    static void rendered(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        view = new Matrix4f(event.getProjectionMatrix()).mul(event.getModelViewMatrix());
        eye = event.getCamera().getPosition();
    }

    /** 지금 화면에 보이는 것을 가려낸다. 월드가 없으면 비어 있다. */
    public static Snapshot snapshot() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return null;
        return new Snapshot(entities(mc), points(mc), ModList.get().isLoaded("fieldguide") ? blocks(mc) : List.of());
    }

    public static void shutter(UUID photo) {
        Snapshot snapshot = snapshot();
        if (snapshot != null) PacketDistributor.sendToServer(snapshot.payload(photo));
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

    /**
     * 꽃처럼 작은 것은 고르게 나눈 점 사이로 빠지므로, 가까운 블록은 하나씩 본다. 종류마다 가장 가까이 보인 자리 하나.
     * 나무처럼 큰 것은 멀어도 {@link #points}에 걸린다.
     */
    private static List<BlockPos> blocks(Minecraft mc) {
        // 확대하면 더 멀리 있는 것도 크게 찍힌다
        int reach = (int) Math.clamp(CLOSE * scale() / NORMAL_SCALE, CLOSE, 2 * CLOSE);
        BlockPos center = BlockPos.containing(eye);
        var frustum = mc.levelRenderer.getFrustum();
        Map<Block, List<BlockPos>> spots = new HashMap<>();
        SectionPos.cube(SectionPos.of(center), reach / 16 + 1).forEach(section -> {
            if (section.y() < mc.level.getMinSection() || section.y() >= mc.level.getMaxSection()) return;
            var blocks = mc.level.getChunk(section.x(), section.z()).getSection(mc.level.getSectionIndexFromSectionY(section.y()));
            BlockPos corner = section.origin();
            if (blocks.hasOnlyAir() || !frustum.isVisible(new AABB(corner).expandTowards(15, 15, 15))) return;
            for (BlockPos inside : BlockPos.betweenClosed(0, 0, 0, 15, 15, 15)) {
                BlockState state = blocks.getBlockState(inside.getX(), inside.getY(), inside.getZ());
                // 꽉 찬 블록은 크므로 점에 맡긴다
                if (state.isAir() || state.canOcclude()) continue;
                BlockPos pos = corner.offset(inside);
                if (pos.closerThan(center, reach)) spots.computeIfAbsent(state.getBlock(), block -> new ArrayList<>()).add(pos);
            }
        });
        List<BlockPos> seen = new ArrayList<>();
        for (List<BlockPos> same : spots.values())
            same.stream().filter(pos -> inPicture(pos.getCenter())).sorted(Comparator.comparingDouble(pos -> pos.distSqr(center))).limit(MAX_TRIES).filter(pos -> visible(mc, pos)).findFirst().ifPresent(seen::add);
        return seen.stream().sorted(Comparator.comparingDouble(pos -> pos.distSqr(center))).limit(SightingPayload.MAX_BLOCKS).toList();
    }

    private static boolean visible(Minecraft mc, BlockPos pos) {
        var shape = mc.level.getBlockState(pos).getShape(mc.level, pos);
        if (shape.isEmpty()) return false;
        AABB box = shape.bounds().move(pos);
        Vec3 middle = box.getCenter();
        if (!inPicture(middle) || box.getSize() / Math.max(0.1, middle.distanceTo(eye)) * scale() / 2 < MIN_HEIGHT) return false;
        var hit = mc.level.clip(new ClipContext(eye, middle, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos);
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
