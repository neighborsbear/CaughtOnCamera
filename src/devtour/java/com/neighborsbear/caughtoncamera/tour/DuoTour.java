package com.neighborsbear.caughtoncamera.tour;

import com.neighborsbear.caughtoncamera.CaughtOnCamera;
import com.neighborsbear.caughtoncamera.api.PhotoRecord;
import com.neighborsbear.caughtoncamera.api.PhotoRecords;
import com.neighborsbear.caughtoncamera.compat.Mods;
import de.maxhenkel.camera.Main;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.Optional;
import java.util.function.Predicate;

/** 두 사람이 같은 순간에 서로를 찍고, Dev의 사진을 Dev2에게 건네 본다. */
@EventBusSubscriber(modid = CaughtOnCamera.ID, value = Dist.CLIENT)
public final class DuoTour {
    private static final boolean ON = "duo".equals(System.getProperty("caughtoncamera.tour"));
    private static long start = -1, done = -1;

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!ON || mc.player == null || mc.level == null || mc.getConnection() == null) return;
        // 두 화면의 속도가 달라도 맞도록 서버 시각을 따른다
        long now = mc.level.getGameTime();
        if (start < 0) start = now / 200 * 200 + 200;
        while (done < now - start) step(mc, ++done);
    }

    private static void step(Minecraft mc, long at) {
        boolean first = mc.player.getScoreboardName().equals("Dev");
        String other = first ? "Dev2" : "Dev";
        var chat = mc.getConnection();
        if (first) {
            if (at == 0) {
                chat.sendCommand("gamemode creative @a");
                chat.sendCommand("time set noon");
                chat.sendCommand("forceload add -16 -16 16 16");
            }
            if (at == 100) chat.sendCommand("fill -5 200 -5 5 200 5 minecraft:stone");
            if (at == 140) {
                chat.sendCommand("clear @a");
                if (Mods.CAMERA) {
                    chat.sendCommand("give @a camera:camera");
                    chat.sendCommand("give @a minecraft:paper 8");
                } else {
                    chat.sendCommand("give @a minecraft:paper 8");
                }
                chat.sendCommand("tp Dev 0.5 201 3.5 180 10");
                chat.sendCommand("tp Dev2 0.5 201 -2.5 0 10");
            }
            if (at == 200) chat.sendCommand("summon minecraft:cow 2.5 201 0.5 {NoAI:1b}");
        }
        if (at == 260) {
            mc.setScreen(null);
            mc.player.getInventory().selected = 0;
        }
        if (at == 300 || at == 340) mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
        if (at == 500) {
            Optional<PhotoRecord> record = PhotoRecords.get(photo(mc, r -> r.photographer().equals(mc.player.getUUID())));
            check("duo sees the other", record.isPresent() && record.get().subjects().size() == 2
                    && record.get().subjects().stream().anyMatch(s -> s.name().equals(Optional.of(other))), record);
        }
        // 고른 칸이 서버에 전해진 뒤에 버린다
        Inventory bag = mc.player.getInventory();
        if (first && at == 510) bag.selected = bag.findSlotMatchingItem(photo(mc, r -> true));
        if (first && at == 520) mc.player.drop(true);
        if (first && at == 530) chat.sendCommand("tp @e[type=item] Dev2");
        if (!first && at == 620) {
            Predicate<PhotoRecord> given = r -> !r.photographer().equals(mc.player.getUUID());
            ItemStack photo = photo(mc, given);
            Optional<PhotoRecord> record = PhotoRecords.get(photo);
            BlockPos where = record.flatMap(PhotoRecord::position).orElse(null);
            var tip = photo.getTooltipLines(Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL);
            tip.forEach(line -> CaughtOnCamera.LOG.info("TOUR tooltip {}", line.getString()));
            check("given photo hides coordinates", where != null && tip.size() > 4
                    && tip.stream().noneMatch(line -> line.getString().contains(where.getX() + ", " + where.getY())), record);
            if (!photo.isEmpty()) bag.selected = bag.findSlotMatchingItem(photo);
        }
        if (!first && at == 640) mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
        if (!first && at == 720) Screenshot.grab(mc.gameDirectory, "duo-given.png", mc.getMainRenderTarget(), text -> {});
        if (at == 760) mc.stop();
    }

    private static ItemStack photo(Minecraft mc, Predicate<PhotoRecord> wanted) {
        return mc.player.getInventory().items.stream().filter(s -> {
            if (!Mods.CAMERA) return false;
            return s.is(Main.IMAGE.get()) && PhotoRecords.get(s).filter(wanted).isPresent();
        }).filter(s -> !s.isEmpty()).findFirst().orElse(ItemStack.EMPTY);
    }

    private static void check(String what, boolean ok, Object found) {
        CaughtOnCamera.LOG.info("TOUR {} {} {}", ok ? "ok" : "FAIL", what, found);
    }
}