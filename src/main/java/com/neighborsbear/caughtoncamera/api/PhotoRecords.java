package com.neighborsbear.caughtoncamera.api;

import com.neighborsbear.caughtoncamera.CaughtOnCamera;
import com.neighborsbear.caughtoncamera.compat.CameraModCompat;
import com.neighborsbear.caughtoncamera.compat.CameraptureCompat;
import com.neighborsbear.caughtoncamera.compat.Mods;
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

    /** 앨범에 든 사진들의 기록. 열쇠는 사진 번호 (Camera Mod의 사진 번호 또는 Camerapture의 사진 UUID) */
    public static Map<UUID, PhotoRecord> inAlbum(HolderLookup.Provider registries, ItemStack album) {
        Map<UUID, PhotoRecord> found = new LinkedHashMap<>();
        if (Mods.CAMERA) CameraModCompat.inAlbum(registries, album, found);
        if (Mods.CAMERAPTURE) CameraptureCompat.inAlbum(album, found);
        return found;
    }
}
