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
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Assis dans un wagon : l'œil et l'orientation de la caméra suivent le wagon, même à l'envers (vue extérieure comprise). */
@Mixin(Camera.class)
public abstract class CameraMixin implements CoasterCamera.Hold {
    @Shadow @Final private Quaternionf rotation;
    @Shadow @Final private Vector3f forwards;
    @Shadow @Final private Vector3f up;
    @Shadow @Final private Vector3f left;
    @Shadow protected abstract void setPosition(Vec3 pos);
    @Shadow private double getMaxZoom(double max) { throw new AssertionError(); }
    @Unique private final Quaternionf parc$rotation = new Quaternionf();
    @Unique private Vec3 parc$eye;

    @Inject(method = "setup", at = @At("TAIL"))
    private void parc$rideTrain(BlockGetter level, Entity entity, boolean detached, boolean mirrored, float pt, CallbackInfo ci) {
        var view = CoasterCamera.view(entity, pt);
        CoasterCamera.active = view != null;
        if (view == null) return;
        parc$rotation.set(CoasterCamera.compose(view.quat(), rotation));
        parc$eye = view.eye();
        parc$hold();
        if (detached) { // vue extérieure : on recule derrière le passager, dans le repère du wagon
            parc$eye = parc$eye.subtract(new Vec3(forwards).scale(getMaxZoom(5)));
            setPosition(parc$eye);
        }
    }

    /** D'autres mods (diegesis) refont l'orientation après nous à partir du lacet et du tangage seuls, donc sans roulis : on remet la nôtre. */
    @Override public void parc$hold() {
        rotation.set(parc$rotation);
        forwards.set(0, 0, 1).rotate(rotation);
        up.set(0, 1, 0).rotate(rotation);
        left.set(1, 0, 0).rotate(rotation);
        setPosition(parc$eye);
    }
}
