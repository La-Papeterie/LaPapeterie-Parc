package fr.lapapeterie.parc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.lapapeterie.parc.coaster.CoasterTrain;
import net.minecraft.world.entity.Entity;
import org.joml.Quaternionf;

/** État partagé entre les mixins de caméra : la caméra suit le wagon (roulis, looping) quand on est assis dedans. */
public final class CoasterCamera {
    public static boolean active;
    public static PoseStack pose;
    static Entity lastVehicle;

    private CoasterCamera() {}

    /**
     * Orientation finale de la caméra, ou null hors wagon. La souris tourne le regard par rapport au wagon (lacet 0 = vers l'avant).
     * @param look rotation de caméra normale (lacet/tangage du joueur)
     */
    public static CoasterTrain.View view(Entity e, float pt) {
        if (!(e.getVehicle() instanceof CoasterTrain t)) { lastVehicle = null; return null; }
        if (lastVehicle != t) { // on vient de monter : regard vers l'avant du wagon
            lastVehicle = t;
            e.setYRot(0); e.setXRot(0); e.yRotO = 0; e.xRotO = 0;
        }
        return t.view(e, pt);
    }

    /** Remet l'orientation et la position du wagon sur la caméra (implémenté par CameraMixin). */
    public interface Hold { void parc$hold(); }

    /** Rotation du monde vers l'écran. La caméra regarde vers +z et l'écran vers -z : il faut le demi-tour, comme le « + 180 » de Minecraft. */
    public static Quaternionf viewMatrix(Quaternionf camera) { return new Quaternionf().rotationY((float) Math.PI).mul(camera.conjugate(new Quaternionf())); }

    /** Tourne un passager avec son wagon, autour de son assise. L'origine de la pose est aux pieds de l'entité. */
    public static void tilt(Entity e, PoseStack pose, float pt) {
        if (!(e.getVehicle() instanceof CoasterTrain t)) return;
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (e == mc.player && mc.screen != null && mc.options.getCameraType().isFirstPerson()) return; // portrait de l'inventaire : reste droit
        var view = t.view(e, pt);
        if (view == null) return;
        double seat = -e.getMyRidingOffset();
        pose.translate(0, seat, 0);
        pose.mulPose(view.quat());
        pose.translate(0, -seat, 0);
    }

    public static Quaternionf compose(Quaternionf wagon, Quaternionf look) { return new Quaternionf(wagon).mul(look); }
}
