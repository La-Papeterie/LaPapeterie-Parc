package fr.lapapeterie.parc.mixin;

import fr.lapapeterie.parc.client.CoasterCamera;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Assis dans un wagon (vue à la première personne) : l'œil et l'orientation de la caméra suivent le wagon, même à l'envers. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow @Final private Quaternionf rotation;
    @Shadow @Final private Vector3f forwards;
    @Shadow @Final private Vector3f up;
    @Shadow @Final private Vector3f left;
    @Shadow protected abstract void setPosition(Vec3 pos);

    @Inject(method = "setup", at = @At("TAIL"))
    private void parc$rideTrain(BlockGetter level, Entity entity, boolean detached, boolean mirrored, float pt, CallbackInfo ci) {
        CoasterCamera.active = false;
        if (detached) return;
        var view = CoasterCamera.view(entity, pt);
        if (view == null) return;
        Quaternionf old = new Quaternionf(rotation);
        Quaternionf now = CoasterCamera.compose(view.quat(), old);
        Quaternionf delta = new Quaternionf(now).mul(old.conjugate());
        forwards.rotate(delta);
        up.rotate(delta);
        left.rotate(delta);
        rotation.set(now);
        setPosition(view.eye());
        CoasterCamera.active = true;
    }
}
