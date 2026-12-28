package com.neighborsbear.caughtoncamera;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.neighborsbear.caughtoncamera.api.PhotoRecord;
import com.neighborsbear.caughtoncamera.api.PhotoRecord.Place;
import com.neighborsbear.caughtoncamera.api.PhotoRecord.PlaceKind;
import com.neighborsbear.caughtoncamera.api.PhotoRecord.Subject;
import com.neighborsbear.caughtoncamera.api.PhotoRecord.Weather;
import com.neighborsbear.caughtoncamera.api.PhotoTakenEvent;
import com.neighborsbear.caughtoncamera.compat.RuralRoutesCompat;
import com.neighborsbear.caughtoncamera.compat.Settlements;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** 셔터가 눌린 순간의 기록을 만들어 두었다가, 그림이 서버에 다 도착해 사진 아이템이 나올 때 붙인다. */
public final class Darkroom {
    public static final TagKey<EntityType<?>> IGNORED_ENTITIES = TagKey.create(Registries.ENTITY_TYPE, CaughtOnCamera.id("not_recorded"));
    public static final TagKey<Structure> IGNORED_STRUCTURES = TagKey.create(Registries.STRUCTURE, CaughtOnCamera.id("not_recorded"));
    private static final int REACH = 256, MAX_SUBJECTS = 24, MAX_PLACES = 3;

    private record Pending(ServerPlayer player, PhotoRecord record, Set<Block> blocks) {}

    private static final Cache<UUID, Pending> PENDING = CacheBuilder.newBuilder().maximumSize(1000).expireAfterWrite(5, TimeUnit.MINUTES).build();

    private Darkroom() {}

    static void receive(SightingPayload sighting, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) PENDING.put(sighting.photo(), new Pending(player, develop(player, sighting), blocks(player, sighting)));
    }

    /** 사진 아이템이 만들어질 때 불린다. 밖에서 올린 그림은 셔터가 없었으므로 기록도 없다. */
    public static void attach(UUID photo, ItemStack stack) {
        Pending pending = PENDING.getIfPresent(photo);
        if (pending == null) return;
        PENDING.invalidate(photo);
        stack.set(CaughtOnCamera.RECORD.get(), pending.record);
        NeoForge.EVENT_BUS.post(new PhotoTakenEvent(pending.player, stack, pending.record, pending.blocks));
    }

    static PhotoRecord develop(ServerPlayer player, SightingPayload sighting) {
        ServerLevel level = player.serverLevel();
        BlockPos stand = player.blockPosition();
        List<BlockPos> points = inReach(player, sighting.points()).toList();

        Map<ResourceLocation, Integer> biomes = new HashMap<>(), structures = new HashMap<>();
        Map<Place, Integer> settlements = new HashMap<>();
        Set<BoundingBox> areas = new HashSet<>();
        for (BlockPos point : points) count(biomes, biome(level, point));
        // 안에서 밖을 찍어도 그곳에서 찍은 사진이므로 선 자리도 본다
        for (BlockPos point : Stream.concat(points.stream(), Stream.of(stand)).toList()) {
            structuresAt(level, point).forEach((id, area) -> {
                count(structures, id);
                areas.add(area);
            });
            Settlements.at(level, point).ifPresent(place -> count(settlements, place));
        }
        boolean coordinates = Settings.COORDINATES.get();
        List<Place> places = new ArrayList<>(most(settlements, MAX_PLACES));
        if (ModList.get().isLoaded("ruralroutes")) places.addAll(RuralRoutesCompat.stations(level, stand, new HashSet<>(points), areas, settlements.keySet(), coordinates));
        most(structures, MAX_PLACES).forEach(id -> places.add(new Place(PlaceKind.STRUCTURE, id.toString(), Optional.empty(), Optional.empty())));

        boolean hasDays = !level.dimensionType().hasFixedTime();
        return new PhotoRecord(sighting.photo(), player.getUUID(), subjects(player, sighting.entities()), places,
                biomes.isEmpty() ? biome(level, stand) : most(biomes, 1).getFirst(), level.dimension(),
                hasDays ? Optional.of(level.getDayTime()) : Optional.empty(), weather(level, stand),
                coordinates ? Optional.of(stand) : Optional.empty());
    }

    private static Stream<BlockPos> inReach(ServerPlayer player, List<BlockPos> spots) {
        return spots.stream().filter(p -> p.closerThan(player.blockPosition(), REACH) && player.level().isLoaded(p));
    }

    private static Set<Block> blocks(ServerPlayer player, SightingPayload sighting) {
        return Stream.concat(inReach(player, sighting.points()), inReach(player, sighting.blocks()))
                .map(p -> player.level().getBlockState(p).getBlock()).collect(Collectors.toSet());
    }

    private static List<Subject> subjects(ServerPlayer player, Collection<Integer> ids) {
        record Key(ResourceLocation type, Optional<String> name) {}
        Map<Key, Integer> counts = new LinkedHashMap<>();
        for (int id : ids.stream().distinct().toList()) {
            if (!(player.level().getEntity(id) instanceof LivingEntity entity) || entity == player || entity.isSpectator()
                    || entity.getType().is(IGNORED_ENTITIES) || entity.distanceTo(player) > REACH) continue;
            boolean named = entity instanceof Player || entity.hasCustomName();
            count(counts, new Key(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()), named ? Optional.of(entity.getName().getString()) : Optional.empty()));
        }
        List<Subject> subjects = new ArrayList<>();
        counts.forEach((key, n) -> subjects.add(new Subject(key.type, key.name, n)));
        return List.copyOf(subjects.subList(0, Math.min(subjects.size(), MAX_SUBJECTS)));
    }

    /** 그 자리에 있는 구조물과 그 구조물이 차지한 범위 */
    private static Map<ResourceLocation, BoundingBox> structuresAt(ServerLevel level, BlockPos pos) {
        var manager = level.structureManager();
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        Map<ResourceLocation, BoundingBox> found = new HashMap<>();
        for (Structure structure : manager.getAllStructuresAt(pos).keySet()) {
            // 구조물 전체 범위가 아니라 실제 건물 조각 안에 있는지 본다
            if (registry.wrapAsHolder(structure).is(IGNORED_STRUCTURES)) continue;
            var start = manager.getStructureWithPieceAt(pos, structure);
            if (start.isValid()) found.put(registry.getKey(structure), start.getBoundingBox());
        }
        return found;
    }

    private static ResourceLocation biome(ServerLevel level, BlockPos pos) {
        return level.getBiome(pos).unwrapKey().orElseThrow().location();
    }

    private static Weather weather(ServerLevel level, BlockPos pos) {
        if (!level.isRaining()) return Weather.CLEAR;
        return switch (level.getBiome(pos).value().getPrecipitationAt(pos)) {
            case NONE -> Weather.CLEAR;
            case SNOW -> Weather.SNOW;
            case RAIN -> level.isThundering() ? Weather.THUNDER : Weather.RAIN;
        };
    }

    private static <T> void count(Map<T, Integer> counts, T key) {
        counts.merge(key, 1, Integer::sum);
    }

    private static <T> List<T> most(Map<T, Integer> counts, int limit) {
        return counts.entrySet().stream().sorted(Map.Entry.<T, Integer>comparingByValue().reversed()).limit(limit).map(Map.Entry::getKey).toList();
    }
}
