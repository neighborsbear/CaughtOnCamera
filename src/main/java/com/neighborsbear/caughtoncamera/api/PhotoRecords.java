package com.neighborsbear.caughtoncamera.api;

import com.neighborsbear.caughtoncamera.CaughtOnCamera;
import de.maxhenkel.camera.ImageData;
import de.maxhenkel.camera.inventory.AlbumInventory;
import de.maxhenkel.camera.items.AlbumItem;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** 다른 모드가 사진 기록을 읽는 곳 */
public final class PhotoRecords {
    private PhotoRecords() {}

    /** 사진 아이템의 기록. 이 모드 없이 찍었거나 밖에서 올린 그림이면 비어 있다. */
    public static Optional<PhotoRecord> get(ItemStack photo) {
        return Optional.ofNullable(photo.get(CaughtOnCamera.RECORD.get()));
    }

    /** 앨범에 든 사진들의 기록. 열쇠는 Camera Mod의 사진 번호 */
    public static Map<UUID, PhotoRecord> inAlbum(HolderLookup.Provider registries, ItemStack album) {
        Map<UUID, PhotoRecord> found = new LinkedHashMap<>();
        if (!(album.getItem() instanceof AlbumItem)) return found;
        AlbumInventory photos = new AlbumInventory(registries, album);
        for (int i = 0; i < photos.getContainerSize(); i++) {
            ItemStack photo = photos.getItem(i);
            ImageData data = ImageData.fromStack(photo);
            if (data != null) get(photo).ifPresent(record -> found.put(data.getId(), record));
        }
        return found;
    }
}
