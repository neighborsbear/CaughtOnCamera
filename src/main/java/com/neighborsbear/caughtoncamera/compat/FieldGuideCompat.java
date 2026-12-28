package com.neighborsbear.caughtoncamera.compat;

import com.evandev.fieldguide.api.EntryUnlockData;
import com.evandev.fieldguide.api.GuideEntry;
import com.evandev.fieldguide.entry.EntryResolver;
import com.evandev.fieldguide.server.ServerFieldGuideManager;
import com.evandev.fieldguide.server.progress.FieldGuideProgressManager;
import com.evandev.fieldguide.server.progress.PlayerFieldGuideProgress;
import com.neighborsbear.caughtoncamera.CaughtOnCamera;
import com.neighborsbear.caughtoncamera.Settings;
import com.neighborsbear.caughtoncamera.api.PhotoTakenEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;

import java.util.Comparator;
import java.util.Set;

/** 찍은 생물과 식물을 도감에 등록한다. 망원경으로 본 것과 똑같이 다룬다. */
public final class FieldGuideCompat {
    private static boolean broken;

    private FieldGuideCompat() {}

    public static void photoTaken(PhotoTakenEvent event) {
        if (broken || !Settings.FIELD_GUIDE.get()) return;
        try {
            var progress = FieldGuideProgressManager.getInstance().getProgress(event.getEntity());
            if (progress == null) return;
            for (var subject : event.getRecord().subjects()) {
                var type = BuiltInRegistries.ENTITY_TYPE.get(subject.type());
                ServerFieldGuideManager.getInstance().getEntriesForTarget(type).forEach(entry -> unlock(progress, event.getEntity(), entry));
            }
            for (Block block : event.getBlocks()) {
                // 참나무 원목은 참나무와 진달래나무 양쪽에 들어 있다. 함께 찍힌 것이 더 많이 맞는 쪽이다
                ServerFieldGuideManager.getInstance().getEntriesForTarget(block).stream()
                        .max(Comparator.comparingLong(entry -> matches(entry, event.getBlocks())))
                        .ifPresent(entry -> unlock(progress, event.getEntity(), entry));
            }
        } catch (LinkageError e) {
            // Field Guide가 바뀌어도 사진은 나와야 한다
            broken = true;
            CaughtOnCamera.LOG.warn("This Field Guide version is not supported", e);
        }
    }

    private static void unlock(PlayerFieldGuideProgress progress, ServerPlayer player, Object entry) {
        var id = EntryResolver.getEntryId(entry);
        if (id != null) progress.tryUnlock(player, id, null, EntryUnlockData.UnlockTrigger.SCAN);
    }

    private static long matches(Object entry, Set<Block> blocks) {
        return entry instanceof GuideEntry guide ? blocks.stream().filter(block -> guide.containsComponent(BuiltInRegistries.BLOCK.getKey(block))).count() : 0;
    }
}
