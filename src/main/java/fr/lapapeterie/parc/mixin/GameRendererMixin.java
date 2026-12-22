package fr.lapapeterie.parc.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.lapapeterie.parc.client.CoasterCamera;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** La matrice de vue de Minecraft ne connaît que lacet et tangage : en wagon on y met toute l'orientation de la caméra (roulis compris). */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void parc$pose(float pt, long time, PoseStack pose, CallbackInfo ci) { CoasterCamera.pose = pose; }

    @Redirect(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getXRot()F"))
    private float parc$xRot(Camera camera) {
        if (!CoasterCamera.active) return camera.getXRot();
        ((CoasterCamera.Hold) camera).parc$hold();
        CoasterCamera.pose.mulPose(CoasterCamera.viewMatrix(camera.rotation()));
        return 0F;
    }

    @Redirect(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getYRot()F"))
    private float parc$yRot(Camera camera) { return CoasterCamera.active ? -180F : camera.getYRot(); }
}
