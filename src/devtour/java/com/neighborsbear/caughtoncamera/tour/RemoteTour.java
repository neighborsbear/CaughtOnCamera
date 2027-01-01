package com.neighborsbear.caughtoncamera.tour;

import com.neighborsbear.caughtoncamera.CaughtOnCamera;
import com.neighborsbear.caughtoncamera.api.PhotoRecords;
import com.neighborsbear.caughtoncamera.compat.Mods;
import de.maxhenkel.camera.Main;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.Optional;

/** 전용 서버에서 한 장 찍어 본다. 싱글플레이는 패킷을 바이트로 바꾸지 않으므로 이것도 필요하다. */
@EventBusSubscriber(modid = CaughtOnCamera.ID, value = Dist.CLIENT)
public final class RemoteTour {
    private static final boolean ON = "remote".equals(System.getProperty("caughtoncamera.tour"));
    private static int ticks;

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!ON || mc.player == null || mc.getConnection() == null) return;
        var chat = mc.getConnection();
        switch (++ticks) {
            case 200 -> {
                chat.sendCommand("gamemode creative");
                if (Mods.CAMERA) {
                    chat.sendCommand("give @s camera:camera");
                }
                chat.sendCommand("give @s minecraft:paper 8");
                chat.sendCommand("fill ~-3 200 ~-6 ~3 200 ~3 minecraft:stone");
                chat.sendCommand("tp @s ~ 201 ~ 180 10");
            }
            case 240 -> chat.sendCommand("execute at @s run summon minecraft:cow ~ ~ ~-4 {NoAI:1b}");
            case 280, 300 -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
            case 420 -> {
                var photo = mc.player.getInventory().items.stream()
                        .filter(s -> Mods.CAMERA ? s.is(Main.IMAGE.get()) : true)
                        .findFirst();
                var record = photo.flatMap(PhotoRecords::get);
                CaughtOnCamera.LOG.info("TOUR {} remote {}", record.isPresent() && record.get().subjects().size() == 1 ? "ok" : "FAIL", record);
                mc.stop();
            }
            default -> {}
        }
    }
}