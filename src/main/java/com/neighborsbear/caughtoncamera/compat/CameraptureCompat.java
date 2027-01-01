package com.neighborsbear.caughtoncamera.compat;

import com.neighborsbear.caughtoncamera.Darkroom;
import com.neighborsbear.caughtoncamera.api.PhotoRecord;
import com.neighborsbear.caughtoncamera.api.PhotoRecords;
import me.chrr.camerapture.entity.PictureFrameEntity;
import me.chrr.camerapture.item.AlbumItem;
import me.chrr.camerapture.item.PictureItem;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.UUID;

/** Camerapture의 사진, 앨범, 액자를 다루는 부분. Camerapture가 있을 때만 불린다. */
public final class CameraptureCompat {
    private CameraptureCompat() {}

    public static void inAlbum(ItemStack album, Map<UUID, PhotoRecord> found) {
        if (!(album.getItem() instanceof AlbumItem)) return;
        for (ItemStack photo : AlbumItem.getPictures(album)) {
            PictureItem.PictureData data = PictureItem.getPictureData(photo);
            if (data != null) PhotoRecords.get(photo).ifPresent(record -> found.put(data.id(), record));
        }
    }

    /** Camerapture가 사진 아이템을 플레이어 인벤토리에 넣기 직전에 서버에서 불린다. */
    public static void attachOnPlace(ItemStack photo) {
        if (photo.isEmpty() || !(photo.getItem() instanceof PictureItem)) return;
        PictureItem.PictureData data = PictureItem.getPictureData(photo);
        if (data != null) Darkroom.attach(data.id(), photo);
    }

    public static ItemStack framePhoto(Entity entity) {
        return entity instanceof PictureFrameEntity frame ? frame.getItemStack() : ItemStack.EMPTY;
    }
}
