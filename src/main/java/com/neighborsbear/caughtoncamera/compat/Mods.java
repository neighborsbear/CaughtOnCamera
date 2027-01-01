package com.neighborsbear.caughtoncamera.compat;

import net.neoforged.fml.ModList;

/** 이 모드가 이어지는 카메라 모드가 설치되어 있는지 */
public final class Mods {
    public static final boolean CAMERA = ModList.get().isLoaded("camera");
    public static final boolean CAMERAPTURE = ModList.get().isLoaded("camerapture");

    private Mods() {}
}
