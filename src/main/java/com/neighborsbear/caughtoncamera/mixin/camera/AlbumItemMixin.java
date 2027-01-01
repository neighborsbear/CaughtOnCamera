package com.neighborsbear.caughtoncamera.mixin.camera;

import com.neighborsbear.caughtoncamera.api.PhotoRecords;
import com.neighborsbear.caughtoncamera.client.Captions;
import de.maxhenkel.camera.items.AlbumItem;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.loading.FMLEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.UUID;

/** 앨범 화면은 사진 번호만 받으므로, 번호를 꺼낼 때 기록도 함께 기억해 둔다. */
@Mixin(value = AlbumItem.class, remap = false)
abstract class AlbumItemMixin {
    @Inject(method = "getImages", at = @At("RETURN"))
    private void caughtoncamera$remember(HolderLookup.Provider registries, ItemStack album, CallbackInfoReturnable<List<UUID>> cir) {
        if (FMLEnvironment.dist.isClient()) Captions.remember(PhotoRecords.inAlbum(registries, album));
    }
}
