package com.neighborsbear.caughtoncamera.compat;

import com.evandev.fieldguide.api.EntryUnlockData;
import com.evandev.fieldguide.entry.EntryResolver;
import com.evandev.fieldguide.server.ServerFieldGuideManager;
import com.evandev.fieldguide.server.progress.FieldGuideProgressManager;
import com.neighborsbear.caughtoncamera.CaughtOnCamera;
import com.neighborsbear.caughtoncamera.Settings;
import com.neighborsbear.caughtoncamera.api.PhotoTakenEvent;
import net.minecraft.core.registries.BuiltInRegistries;

/** 찍은 생물을 도감에 등록한다. 망원경으로 본 것과 똑같이 다룬다. */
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
                for (Object entry : ServerFieldGuideManager.getInstance().getEntriesForTarget(type)) {
                    var id = EntryResolver.getEntryId(entry);
                    if (id != null) progress.tryUnlock(event.getEntity(), id, null, EntryUnlockData.UnlockTrigger.SCAN);
                }
            }
        } catch (LinkageError e) {
            // Field Guide가 바뀌어도 사진은 나와야 한다
            broken = true;
            CaughtOnCamera.LOG.warn("This Field Guide version is not supported", e);
        }
    }
}
