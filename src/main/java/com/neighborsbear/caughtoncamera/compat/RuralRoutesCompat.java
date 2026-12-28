package com.neighborsbear.caughtoncamera.compat;

import com.neighborsbear.caughtoncamera.CaughtOnCamera;
import com.neighborsbear.caughtoncamera.api.PhotoRecord.Place;
import com.neighborsbear.caughtoncamera.api.PhotoRecord.PlaceKind;
import github.mczme.ruralroutes.blockentity.TradeStationBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/** Rural Routes 무역소. 무역소 블록은 보통 집 안에 있으므로, 찍힌 마을이나 정착지에 딸린 무역소를 찾는다. */
public final class RuralRoutesCompat {
    private static final int CHUNKS = 12;
    private static boolean broken;

    private RuralRoutesCompat() {}

    /**
     * @param seen        화면에 보인 블록 자리
     * @param areas       찍힌 구조물의 범위
     * @param settlements 찍힌 정착지
     */
    public static List<Place> stations(ServerLevel level, BlockPos stand, Set<BlockPos> seen, Collection<BoundingBox> areas, Collection<Place> settlements, boolean coordinates) {
        if (broken) return List.of();
        try {
            // 이미 불러온 청크만 본다. 사진 때문에 청크를 새로 만들지 않는다
            return ChunkPos.rangeClosed(new ChunkPos(stand), CHUNKS).map(pos -> level.getChunkSource().getChunkNow(pos.x, pos.z))
                    .flatMap(chunk -> chunk == null ? Stream.empty() : chunk.getBlockEntities().values().stream())
                    .filter(entity -> entity instanceof TradeStationBlockEntity station && station.getVillageTheme() != null)
                    .filter(entity -> belongs(level, entity.getBlockPos(), seen, areas, settlements))
                    .min(Comparator.comparingDouble(entity -> entity.getBlockPos().distSqr(stand)))
                    .map(entity -> List.of(new Place(PlaceKind.TRADE_STATION, ((TradeStationBlockEntity) entity).getVillageTheme().toString(), Optional.empty(),
                            coordinates ? Optional.of(entity.getBlockPos().immutable()) : Optional.empty()))).orElse(List.of());
        } catch (LinkageError e) {
            broken = true;
            CaughtOnCamera.LOG.warn("This Rural Routes version is not supported", e);
            return List.of();
        }
    }

    private static boolean belongs(ServerLevel level, BlockPos pos, Set<BlockPos> seen, Collection<BoundingBox> areas, Collection<Place> settlements) {
        return seen.contains(pos) || areas.stream().anyMatch(area -> area.isInside(pos))
                || !settlements.isEmpty() && Settlements.at(level, pos).filter(settlements::contains).isPresent();
    }
}
