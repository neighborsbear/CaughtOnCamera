package com.neighborsbear.caughtoncamera.mixin.camerapture;

import com.neighborsbear.caughtoncamera.client.CameraptureClientCompat;
import me.chrr.camerapture.picture.PictureTaker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.UUID;

@Mixin(value = PictureTaker.class, remap = false)
abstract class PictureTakerMixin {
    @Shadow
    private boolean takingPicture;

    @Shadow
    private BufferedImage picture;

    /** 스크린샷을 찍는 바로 그 프레임의 화면을 기억해 둔다 */
    @Inject(method = "renderTickEnd", at = @At("HEAD"))
    private void caughtoncamera$remember(CallbackInfo ci) {
        if (this.takingPicture) CameraptureClientCompat.rememberShot();
    }

    /** 서버가 사진 번호를 배정해 업로드를 요청하면 그 번호로 기록을 보낸다 */
    @Inject(method = "uploadStoredPicture", at = @At("HEAD"))
    private void caughtoncamera$upload(UUID photo, CallbackInfo ci) {
        // 파일에서 올리는 그림은 picture만 채우고 셔터 화면은 없다
        if (this.picture != null) CameraptureClientCompat.upload(photo);
    }

    /** 파일 업로드는 카메라로 찍은 것이 아니므로 남아 있던 셔터 화면을 버린다 */
    @Inject(method = "tryUploadFile", at = @At("HEAD"))
    private void caughtoncamera$forget(Path path, CallbackInfo ci) {
        CameraptureClientCompat.forgetShot();
    }
}
