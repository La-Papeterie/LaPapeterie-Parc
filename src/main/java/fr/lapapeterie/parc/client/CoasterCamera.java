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

    public static Quaternionf compose(Quaternionf wagon, Quaternionf look) { return new Quaternionf(wagon).mul(look); }
}
