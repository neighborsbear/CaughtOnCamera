package com.neighborsbear.caughtoncamera.compat;

import com.neighborsbear.caughtoncamera.api.PhotoRecord;
import com.neighborsbear.caughtoncamera.api.PhotoRecords;
import de.maxhenkel.camera.ImageData;
import de.maxhenkel.camera.entities.ImageEntity;
import de.maxhenkel.camera.gui.LecternAlbumScreen;
import de.maxhenkel.camera.inventory.AlbumInventory;
import de.maxhenkel.camera.items.AlbumItem;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.UUID;

/** Camera Mod의 사진, 앨범, 액자, 화면을 다루는 부분. Camera Mod가 있을 때만 불린다. */
public final class CameraModCompat {
    private CameraModCompat() {}

    public static void inAlbum(HolderLookup.Provider registries, ItemStack album, Map<UUID, PhotoRecord> found) {
        if (!(album.getItem() instanceof AlbumItem)) return;
        AlbumInventory photos = new AlbumInventory(registries, album);
        for (int i = 0; i < photos.getContainerSize(); i++) {
            ItemStack photo = photos.getItem(i);
            ImageData data = ImageData.fromStack(photo);
            if (data != null) PhotoRecords.get(photo).ifPresent(record -> found.put(data.getId(), record));
        }
    }

    public static boolean isLecternAlbumScreen(Screen screen) {
        return screen instanceof LecternAlbumScreen;
    }

    public static ItemStack framePhoto(Entity entity) {
        return entity instanceof ImageEntity frame ? frame.getItem() : ItemStack.EMPTY;
    }
}
