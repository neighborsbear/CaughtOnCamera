package com.neighborsbear.caughtoncamera.client;

import com.neighborsbear.caughtoncamera.Settings;
import com.neighborsbear.caughtoncamera.api.PhotoRecord;
import com.neighborsbear.caughtoncamera.api.PhotoRecords;
import com.neighborsbear.caughtoncamera.compat.CameraModCompat;
import com.neighborsbear.caughtoncamera.compat.CameraptureCompat;
import com.neighborsbear.caughtoncamera.compat.Mods;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 사진 기록을 보여 주는 세 곳: 아이템 설명, 크게 펼친 사진과 앨범, 벽에 걸린 액자 */
public final class Captions {
    private static final double FRAME_REACH = 12;
    private static final int LINE = 10, WHITE = 0xFFFFFFFF, GRAY = 0xFFB8B8B8;
    /** Camerapture 사진 화면에서 사진 아래에 남는 띠의 높이 */
    private static final int CAMERAPTURE_BAND = 24;

    /** 펼친 화면은 사진 번호만 알고 있어서, 번호로 기록을 찾는다 */
    private static final Map<UUID, PhotoRecord> KNOWN = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, PhotoRecord> eldest) {
            return size() > 512;
        }
    };

    private Captions() {}

    public static synchronized void remember(Map<UUID, PhotoRecord> records) {
        KNOWN.putAll(records);
    }

    private static synchronized PhotoRecord known(UUID photo) {
        return KNOWN.get(photo);
    }

    static void tooltip(ItemTooltipEvent event) {
        PhotoRecords.get(event.getItemStack()).ifPresent(record -> {
            List<Component> lines = event.getToolTip();
            // 이름, 찍은 사람, 날짜 다음. F3+H의 자세한 줄보다는 위
            int at = Math.min(3, lines.size());
            List<Component> added = new ArrayList<>();
            List<Component> places = Words.places(record);
            if (!places.isEmpty()) added.add(line("place", Words.join(places, ", ")));
            added.add(line("biome", Words.region(record)));
            Words.time(record).ifPresent(time -> added.add(line("when", time)));
            // 남이 준 사진에는 좌표를 보여 주지 않는다
            var viewer = Minecraft.getInstance().player;
            if (viewer != null && viewer.getUUID().equals(record.photographer())) record.position().ifPresent(pos -> added.add(line("position", Component.literal(pos.getX() + ", " + pos.getY() + ", " + pos.getZ()))));
            if (!record.subjects().isEmpty()) {
                // 길면 여러 줄로
                List<Component> subjects = Words.subjects(record);
                added.add(line("subjects", Words.join(subjects.subList(0, Math.min(4, subjects.size())), ", ")));
                for (int i = 4; i < subjects.size(); i += 5)
                    added.add(Component.literal("  ").append(Words.join(subjects.subList(i, Math.min(i + 5, subjects.size())), ", ")).withStyle(ChatFormatting.DARK_GRAY));
            }
            lines.addAll(at, added);
        });
    }

    private static Component line(String key, Component value) {
        return Component.translatable(Words.KEY + "tooltip." + key, value.copy().withStyle(ChatFormatting.DARK_GRAY)).withStyle(ChatFormatting.GRAY);
    }

    /** Camera Mod 사진은 화면 가운데 80%에 그려진다. 남는 아래쪽에 적고, 독서대에서는 단추를 피해 위쪽에 적는다. */
    public static void underPhoto(GuiGraphics graphics, int width, int height, float z, UUID photo) {
        PhotoRecord record = known(photo);
        if (record == null || !Settings.SCREEN_CAPTION.get()) return;
        Font font = Minecraft.getInstance().font;
        List<Component> lines = lines(font, record, null, (int) (width * 0.9));
        int margin = height / 10, tall = lines.size() * LINE - 1;
        boolean lectern = Mods.CAMERA && CameraModCompat.isLecternAlbumScreen(Minecraft.getInstance().screen);
        int y = Math.max(0, (margin - tall) / 2) + (lectern ? 0 : height - margin);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, z + 1);
        draw(graphics, font, lines, width / 2, y);
        graphics.pose().popPose();
    }

    /** Camerapture 사진 화면은 사진 아래에 24픽셀 띠가 비어 있다. 독서대에서는 띠의 단추를 피해 위쪽 띠에 적는다. */
    public static void underCamerapturePhoto(GuiGraphics graphics, int width, int height, ItemStack photo, boolean lectern) {
        if (!Settings.SCREEN_CAPTION.get()) return;
        PhotoRecord record = PhotoRecords.get(photo).orElse(null);
        if (record == null) return;
        Font font = Minecraft.getInstance().font;
        List<Component> lines = lines(font, record, null, (int) (width * 0.9));
        int tall = lines.size() * LINE - 1;
        int top = lectern ? 0 : height - CAMERAPTURE_BAND;
        draw(graphics, font, lines, width / 2, top + Math.max(0, (CAMERAPTURE_BAND - tall) / 2));
    }

    static void onFrame(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.hideGui || mc.screen != null || mc.player == null || !Settings.FRAME_CAPTION.get()) return;
        ItemStack photo = lookedAt(mc, delta.getGameTimeDeltaPartialTick(true));
        PhotoRecord record = PhotoRecords.get(photo).orElse(null);
        if (record == null) return;
        int width = graphics.guiWidth();
        List<Component> lines = lines(mc.font, record, photo.get(DataComponents.CUSTOM_NAME), (int) (width * 0.6));
        int wide = lines.stream().mapToInt(mc.font::width).max().orElse(0) / 2 + 5;
        // 사진을 가리지 않게 단축바 위에. 손에 든 아이템 이름이 나오는 자리보다도 위
        int y = graphics.guiHeight() - 66 - lines.size() * LINE;
        graphics.fill(width / 2 - wide, y - 4, width / 2 + wide, y + lines.size() * LINE + 2, 0x90000000);
        draw(graphics, mc.font, lines, width / 2, y);
    }

    private static ItemStack lookedAt(Minecraft mc, float partial) {
        Vec3 eye = mc.player.getEyePosition(partial), look = mc.player.getViewVector(partial).scale(FRAME_REACH);
        HitResult wall = mc.level.clip(new ClipContext(eye, eye.add(look), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(mc.player, eye, wall.getLocation(), mc.player.getBoundingBox().expandTowards(look).inflate(1),
                entity -> !entity.isSpectator() && entity.isPickable(), FRAME_REACH * FRAME_REACH);
        if (hit == null) return ItemStack.EMPTY;
        ItemStack photo = Mods.CAMERA ? CameraModCompat.framePhoto(hit.getEntity()) : ItemStack.EMPTY;
        if (photo.isEmpty() && Mods.CAMERAPTURE) photo = CameraptureCompat.framePhoto(hit.getEntity());
        return photo;
    }

    /** 첫 줄은 어디서 언제, 둘째 줄은 누가 찍혔는지 */
    private static List<Component> lines(Font font, PhotoRecord record, Component title, int width) {
        List<Component> where = new ArrayList<>(Words.places(record));
        where.add(Words.region(record));
        Words.time(record).ifPresent(where::add);
        List<Component> lines = new ArrayList<>();
        if (title != null) lines.add(title.copy().withStyle(ChatFormatting.ITALIC));
        lines.add(fit(font, where, "  ·  ", width));
        List<Component> subjects = Words.subjects(record);
        if (!subjects.isEmpty()) lines.add(fit(font, subjects, ", ", width));
        return lines;
    }

    /** 넘치면 뒤에서부터 빼고 몇 개를 뺐는지 적는다 */
    private static Component fit(Font font, List<Component> parts, String between, int width) {
        for (int shown = parts.size(); shown > 1; shown--) {
            var text = Words.join(parts.subList(0, shown), between);
            if (shown < parts.size()) text.append(" ").append(Component.translatable(Words.KEY + "more", parts.size() - shown));
            if (font.width(text) <= width) return text;
        }
        return parts.getFirst();
    }

    private static void draw(GuiGraphics graphics, Font font, List<Component> lines, int center, int y) {
        for (int i = 0; i < lines.size(); i++)
            graphics.drawCenteredString(font, lines.get(i), center, y + i * LINE, i == lines.size() - 1 && i > 0 ? GRAY : WHITE);
    }
}
