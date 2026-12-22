package fr.lapapeterie.parc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import fr.lapapeterie.parc.coaster.CoasterTrain;
import fr.lapapeterie.parc.coaster.TrackSegment;
import fr.lapapeterie.parc.coaster.WagonDesign;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

/** Dessine chaque wagon orienté selon le rail, plus simple de loin. */
public class TrainRenderer extends EntityRenderer<CoasterTrain> {
    public TrainRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

    @Override public void render(CoasterTrain train, float yaw, float pt, PoseStack pose, MultiBufferSource buf, int light) {
        if (train.frames == null) return;
        Vec3 base = new Vec3(train.xo, train.yo, train.zo).lerp(train.position(), pt);
        String compo = train.composition();
        for (int i = 0; i < train.frames.length; i++) {
            TrackSegment.Frame a = train.prevFrames != null && i < train.prevFrames.length ? train.prevFrames[i] : train.frames[i], b = train.frames[i];
            Vec3 pos = a.pos().lerp(b.pos(), pt);
            Vec3 t = a.tangent().lerp(b.tangent(), pt).normalize(), up = a.up().lerp(b.up(), pt).normalize();
            Vec3 right = t.cross(up).normalize();
            up = right.cross(t);
            // colonnes : x = droite du wagon (-right, l'axe x Minecraft est à gauche quand on regarde +z), y = haut, z = avant
            Matrix3f basis = new Matrix3f((float) -right.x, (float) -right.y, (float) -right.z,
                    (float) up.x, (float) up.y, (float) up.z, (float) t.x, (float) t.y, (float) t.z);
            pose.pushPose();
            Vec3 d = pos.subtract(base);
            pose.translate(d.x, d.y, d.z);
            pose.mulPose(new Quaternionf().setFromNormalized(basis));
            double drop = train.drop(i);
            if (drop > 0) { // flotte : enfoncé dans l'eau, il tangue doucement
                float tt = (train.level().getGameTime() + pt) * 0.11F + i * 1.7F;
                pose.translate(0, -drop + Math.sin(tt) * 0.025, 0);
                pose.mulPose(Axis.ZP.rotationDegrees((float) Math.sin(tt * 0.8) * 1.6F));
                pose.mulPose(Axis.XP.rotationDegrees((float) Math.sin(tt * 0.65 + 1) * 1.2F));
            }
            int l = LevelRenderer.getLightColor(train.level(), BlockPos.containing(pos.add(0, 0.5, 0)));
            // barres de sécurité : elles descendent avant le départ et se relèvent à l'arrivée en station
            float closed = Mth.lerp(pt, train.barsPrev, train.barsNow) / 100F;
            closed = closed * closed * (3 - 2 * closed);
            var design = train.design(i);
            double near = pos.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition());
            WagonRender.draw(design == null ? WagonDesign.DEFAUT : design, i < compo.length() && compo.charAt(i) == CoasterTrain.HEAD, closed, pose, buf, l, near < 14 * 14 ? 2 : near < 72 * 72 ? 1 : 0);
            pose.popPose();
        }
        super.render(train, yaw, pt, pose, buf, light);
    }

    @Override public boolean shouldRender(CoasterTrain e, Frustum f, double x, double y, double z) { return f.isVisible(e.getBoundingBox().inflate(2)); }
    @Override public ResourceLocation getTextureLocation(CoasterTrain e) { return InventoryMenu.BLOCK_ATLAS; }
}
