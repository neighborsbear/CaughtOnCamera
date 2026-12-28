package com.neighborsbear.caughtoncamera.compat;

import com.neighborsbear.caughtoncamera.CaughtOnCamera;
import com.neighborsbear.caughtoncamera.api.PhotoRecord.Place;
import com.neighborsbear.caughtoncamera.api.PhotoRecord.PlaceKind;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;
import java.util.Optional;

/** MineColonies 정착지. Colony Dynasty의 정착지도 이것이다. 없어도 되는 모드라 이름으로만 찾아 부른다. */
public final class Settlements {
    private static Object manager;
    private static Method colonyAt, name, number;
    private static boolean off = !ModList.get().isLoaded("minecolonies");

    private Settlements() {}

    public static Optional<Place> at(Level level, BlockPos pos) {
        if (off) return Optional.empty();
        try {
            if (manager == null) {
                Class<?> type = Class.forName("com.minecolonies.api.colony.IColonyManager");
                colonyAt = type.getMethod("getColonyByPosFromWorld", Level.class, BlockPos.class);
                Class<?> colony = Class.forName("com.minecolonies.api.colony.IColony");
                name = colony.getMethod("getName");
                number = colony.getMethod("getID");
                manager = type.getMethod("getInstance").invoke(null);
            }
            Object colony = colonyAt.invoke(manager, level, pos);
            if (colony == null) return Optional.empty();
            return Optional.of(new Place(PlaceKind.SETTLEMENT, String.valueOf(number.invoke(colony)), Optional.ofNullable((String) name.invoke(colony)), Optional.empty()));
        } catch (ReflectiveOperationException e) {
            off = true;
            CaughtOnCamera.LOG.warn("MineColonies settlement names are not available", e);
            return Optional.empty();
        }
    }
}
