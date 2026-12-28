package com.neighborsbear.caughtoncamera.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 사진 한 장의 기록. 찍는 순간 화면에 실제로 보인 것만 담는다.
 *
 * @param photo        Camera Mod의 사진 번호. 복사한 사진도 번호가 같다
 * @param photographer 찍은 사람
 * @param subjects     찍힌 생물과 사람. 화면에 크게 나온 것부터
 * @param places       찍힌 정착지, 무역소, 구조물 차례. 같은 종류끼리는 화면을 많이 차지한 것부터
 * @param biome        화면에 가장 많이 보인 생물군계
 * @param dayTime      찍은 때의 게임 시각. 밤낮이 없는 차원이면 비어 있다
 * @param position     찍은 사람이 서 있던 자리. 서버 설정으로 끄면 비어 있다. 화면에는 찍은 사람에게만 보여 준다
 */
public record PhotoRecord(UUID photo, UUID photographer, List<Subject> subjects, List<Place> places, ResourceLocation biome,
                          ResourceKey<Level> dimension, Optional<Long> dayTime, Weather weather, Optional<BlockPos> position) {

    public static final Codec<PhotoRecord> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("photo").forGetter(PhotoRecord::photo),
            UUIDUtil.CODEC.fieldOf("photographer").forGetter(PhotoRecord::photographer),
            Subject.CODEC.listOf().optionalFieldOf("subjects", List.of()).forGetter(PhotoRecord::subjects),
            Place.CODEC.listOf().optionalFieldOf("places", List.of()).forGetter(PhotoRecord::places),
            ResourceLocation.CODEC.fieldOf("biome").forGetter(PhotoRecord::biome),
            ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(PhotoRecord::dimension),
            Codec.LONG.optionalFieldOf("day_time").forGetter(PhotoRecord::dayTime),
            Weather.CODEC.optionalFieldOf("weather", Weather.CLEAR).forGetter(PhotoRecord::weather),
            BlockPos.CODEC.optionalFieldOf("position").forGetter(PhotoRecord::position)
    ).apply(i, PhotoRecord::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, PhotoRecord> STREAM_CODEC = ByteBufCodecs.fromCodecWithRegistries(CODEC);

    /** 이 정착지가 찍혔는지. id는 MineColonies의 정착지 번호이고 차원마다 따로 센다. */
    public boolean showsSettlement(ResourceKey<Level> in, int colony) {
        return dimension == in && places.stream().anyMatch(place -> place.kind == PlaceKind.SETTLEMENT && place.id.equals(String.valueOf(colony)));
    }

    /** 이 종류의 생물이 찍혔는지 */
    public boolean showsEntity(ResourceLocation type) {
        return subjects.stream().anyMatch(subject -> subject.type.equals(type));
    }

    /**
     * @param id       정착지면 정착지 번호, 무역소면 마을 테마 id, 구조물이면 구조물 id
     * @param name     찍은 때의 이름. 정착지에만 있다
     * @param position 무역소의 자리. 서버 설정에서 좌표를 끄면 비어 있다
     */
    public record Place(PlaceKind kind, String id, Optional<String> name, Optional<BlockPos> position) {
        public static final Codec<Place> CODEC = RecordCodecBuilder.create(i -> i.group(
                PlaceKind.CODEC.fieldOf("kind").forGetter(Place::kind),
                Codec.STRING.fieldOf("id").forGetter(Place::id),
                Codec.STRING.optionalFieldOf("name").forGetter(Place::name),
                BlockPos.CODEC.optionalFieldOf("position").forGetter(Place::position)
        ).apply(i, Place::new));
    }

    public enum PlaceKind implements StringRepresentable {
        /** MineColonies 정착지. Colony Dynasty의 정착지도 여기에 든다 */
        SETTLEMENT("settlement"),
        /** Rural Routes 무역소 */
        TRADE_STATION("trade_station"),
        STRUCTURE("structure");

        public static final Codec<PlaceKind> CODEC = StringRepresentable.fromEnum(PlaceKind::values);
        private final String id;

        PlaceKind(String id) {
            this.id = id;
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }

    /** 같은 종류는 하나로 묶고 센다. 이름이 있는 생물과 사람은 따로 적는다. */
    public record Subject(ResourceLocation type, Optional<String> name, int count) {
        public static final Codec<Subject> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("type").forGetter(Subject::type),
                Codec.STRING.optionalFieldOf("name").forGetter(Subject::name),
                Codec.INT.optionalFieldOf("count", 1).forGetter(Subject::count)
        ).apply(i, Subject::new));
    }

    public enum Weather implements StringRepresentable {
        CLEAR("clear"), RAIN("rain"), SNOW("snow"), THUNDER("thunder");

        public static final Codec<Weather> CODEC = StringRepresentable.fromEnum(Weather::values);
        private final String id;

        Weather(String id) {
            this.id = id;
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }
}
