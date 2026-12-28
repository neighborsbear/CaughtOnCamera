package com.neighborsbear.caughtoncamera.client;

import com.neighborsbear.caughtoncamera.api.PhotoRecord;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.apache.commons.lang3.text.WordUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 기록을 보는 사람의 언어로 옮긴다 */
final class Words {
    static final String KEY = "caughtoncamera.";

    private Words() {}

    static List<Component> places(PhotoRecord record) {
        List<Component> places = new ArrayList<>();
        for (PhotoRecord.Place place : record.places()) {
            ResourceLocation id = ResourceLocation.tryParse(place.id());
            places.add(switch (place.kind()) {
                case SETTLEMENT -> Component.literal(place.name().orElse(place.id()));
                case TRADE_STATION -> station(id);
                case STRUCTURE -> named("structure", id);
            });
        }
        return places;
    }

    /** Rural Routes는 테마 이름을 이름 공간 없이 번역해 둔다 */
    private static Component station(ResourceLocation theme) {
        String key = "ruralroutes.theme." + theme.getPath();
        return Component.translatable(KEY + "trade_station", Language.getInstance().has(key) ? Component.translatable(key) : named("theme", theme));
    }

    /** 오버월드가 아니면 차원도 함께 */
    static Component region(PhotoRecord record) {
        Component biome = named("biome", record.biome());
        if (record.dimension() == Level.OVERWORLD) return biome;
        return Component.translatable(KEY + "region", named("dimension", record.dimension().location()), biome);
    }

    static Optional<Component> time(PhotoRecord record) {
        return record.dayTime().map(time -> {
            long hour = Math.floorMod(time, 24000L);
            String part = hour < 3000 ? "morning" : hour < 9000 ? "noon" : hour < 11500 ? "afternoon" : hour < 13500 ? "sunset" : hour < 22500 ? "night" : "dawn";
            MutableComponent text = Component.translatable(KEY + "time", time / 24000 + 1, Component.translatable(KEY + "time." + part));
            if (record.weather() == PhotoRecord.Weather.CLEAR) return text;
            return Component.translatable(KEY + "time.weather", text, Component.translatable(KEY + "weather." + record.weather().getSerializedName()));
        });
    }

    static List<Component> subjects(PhotoRecord record) {
        return record.subjects().stream().map(subject -> {
            Component name = subject.name().<Component>map(Component::literal).orElseGet(() -> BuiltInRegistries.ENTITY_TYPE.getOptional(subject.type())
                    .map(type -> (Component) type.getDescription()).orElseGet(() -> named("entity", subject.type())));
            return subject.count() == 1 ? name : (Component) Component.translatable(KEY + "count", name, subject.count());
        }).toList();
    }

    static MutableComponent join(List<Component> parts, String between) {
        MutableComponent text = Component.empty();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) text.append(between);
            text.append(parts.get(i));
        }
        return text;
    }

    /** 이름이 번역되어 있지 않은 모드의 것은 id를 읽기 좋게 고친다 */
    private static Component named(String kind, ResourceLocation id) {
        String key = id.toLanguageKey(kind);
        if (Language.getInstance().has(key)) return Component.translatable(key);
        String path = id.getPath();
        return Component.literal(WordUtils.capitalize(path.substring(path.lastIndexOf('/') + 1).replace('_', ' ')));
    }
}
