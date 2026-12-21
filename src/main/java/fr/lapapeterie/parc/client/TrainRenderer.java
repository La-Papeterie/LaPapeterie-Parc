package fr.lapapeterie.parc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import fr.lapapeterie.parc.Parc;
import fr.lapapeterie.parc.coaster.CoasterTrain;
import fr.lapapeterie.parc.coaster.TrackSegment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

/** Dessine chaque wagon (modèle de l'objet wagon_tete ou wagon, y = 8 px au niveau des rails) orienté selon le rail. */
public class TrainRenderer extends EntityRenderer<CoasterTrain> {
    final ItemStack bar = new ItemStack(Parc.WAGON_BARRE);
    /** Charnières des barres, au-dessus des dossiers : (x, z) en pixels du modèle, à 28,5 px de hauteur. */
    static final double[][] HINGES = { { 4, 8 }, { 12, 8 }, { 4, -3.2 }, { 12, -3.2 } };
    final ItemStack head = new ItemStack(Parc.WAGON_TETE), car = new ItemStack(Parc.WAGON);

    public TrainRenderer(EntityRendererProvider.Context ctx) { super(ctx); }

    @Override public void render(CoasterTrain train, float yaw, float pt, PoseStack pose, MultiBufferSource buf, int light) {
        if (train.frames == null) return;
        Vec3 base = new Vec3(train.xo, train.yo, train.zo).lerp(train.position(), pt);
        String compo = train.composition();
        for (int i = 0; i < train.frames.length; i++) {
            ItemStack wagon = i < compo.length() && compo.charAt(i) == CoasterTrain.HEAD ? head : car;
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
            if (design != null) WagonRender.draw(design, i < compo.length() && compo.charAt(i) == CoasterTrain.HEAD, closed, pose, buf, l, train.level(), train.getId() * 7 + i,
                    pos.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()) < 48 * 48);
            else Minecraft.getInstance().getItemRenderer().renderStatic(wagon, ItemDisplayContext.NONE, l, OverlayTexture.NO_OVERLAY,
                    pose, buf, train.level(), train.getId() * 7 + i);
            if (design == null) for (double[] h : HINGES) {
                pose.pushPose();
                pose.translate((h[0] - 8) / 16, (28.5 - 8) / 16, (h[1] - 8) / 16);
                pose.mulPose(Axis.XP.rotationDegrees(-100 * (1 - closed)));
                Minecraft.getInstance().getItemRenderer().renderStatic(bar, ItemDisplayContext.NONE, l, OverlayTexture.NO_OVERLAY,
                        pose, buf, train.level(), train.getId() * 7 + i);
                pose.popPose();
            }
            pose.popPose();
        }
        super.render(train, yaw, pt, pose, buf, light);
    }

    @Override public boolean shouldRender(CoasterTrain e, Frustum f, double x, double y, double z) { return true; }
    @Override public ResourceLocation getTextureLocation(CoasterTrain e) { return InventoryMenu.BLOCK_ATLAS; }
}
