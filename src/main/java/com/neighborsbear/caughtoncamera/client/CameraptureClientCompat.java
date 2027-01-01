package com.neighborsbear.caughtoncamera.client;

import com.neighborsbear.caughtoncamera.SightingPayload;
import me.chrr.camerapture.gui.AlbumLecternScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/** Camerapture 클라이언트에서 촬영 화면을 기억했다가 사진 번호가 정해지면 보낸다. */
public final class CameraptureClientCompat {
    private static final AtomicReference<Viewfinder.Snapshot> SHOT = new AtomicReference<>();

    private CameraptureClientCompat() {}

    /** 카메라 셔터가 눌린 프레임의 화면을 기억해 둔다. */
    public static void rememberShot() {
        SHOT.set(Viewfinder.snapshot());
    }

    /** 파일에서 올리는 그림은 셔터가 없으므로 지운다. */
    public static void forgetShot() {
        SHOT.set(null);
    }

    /** 서버가 사진 번호를 배정하면 그 번호로 기록을 보낸다. 업로드는 다른 스레드에서 불리므로 메인 스레드로 넘긴다. */
    public static void upload(UUID photo) {
        Viewfinder.Snapshot shot = SHOT.getAndSet(null);
        if (shot == null) return;
        SightingPayload payload = shot.payload(photo);
        Minecraft.getInstance().execute(() -> PacketDistributor.sendToServer(payload));
    }

    public static void caption(GuiGraphics graphics, ItemStack photo) {
        boolean lectern = Minecraft.getInstance().screen instanceof AlbumLecternScreen;
        Captions.underCamerapturePhoto(graphics, graphics.guiWidth(), graphics.guiHeight(), photo, lectern);
    }
}
