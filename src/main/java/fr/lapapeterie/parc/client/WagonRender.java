package fr.lapapeterie.parc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.lapapeterie.parc.coaster.WagonItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Dessine un wagon d'après son plan : châssis, roues, coque, sièges, barrières animées et titre sur les flancs. Origine : centre du rail, avant vers +z. */
public final class WagonRender {
    /** Charnières des barres, au-dessus des dossiers : (x, z) en blocs. */
    private static final float[][] HINGES = { { -0.25F, 0 }, { 0.25F, 0 }, { -0.25F, -0.7F }, { 0.25F, -0.7F } };
    private static final float HINGE_Y = 20.5F / 16;
    /** Demi-largeur de chaque coque à la hauteur du titre. */
    private static final float[] FLANK = { 0.675F, 0.655F, 0.70F, 0.70F, 0.725F, 0.735F };

    private WagonRender() {}

    private static void piece(String name, boolean near, int body, int accent, int motif, PoseStack pose, MultiBufferSource buf, int light) {
        Mesh.get(near ? name : name + "_loin").draw(pose.last(), buf.getBuffer(RenderType.entityCutoutNoCull(WagonTexture.get(name, body, accent, motif))), light);
    }

    /** closed : 0 = barrières levées, 1 = baissées. detail : 2 = tout, 1 = formes simplifiées, 0 = coque seule. */
    public static void draw(CompoundTag d, boolean head, float closed, PoseStack pose, MultiBufferSource buf, int light, int detail) {
        int body = d.getInt("C0"), accent = d.getInt("C1"), hull = d.getInt("Hull"), wheel = d.getInt("Wheel"), bar = d.getInt("Bar");
        boolean near = detail == 2;
        piece("hull_" + hull + (head ? "_head" : "_car"), near, body, accent, d.getInt("Motif"), pose, buf, light);
        if (detail == 0) return;
        if (wheel < 3) { // roues « aucune » : bateau, pas de châssis
            piece("chassis", near, 0, 0, 0, pose, buf, light);
            piece("wheel_" + wheel, near, 0, 0, 0, pose, buf, light);
        }
        piece("seat_" + d.getInt("Seat"), near, 0, accent, 0, pose, buf, light);
        if (bar < 2) for (float[] h : HINGES) {
            pose.pushPose();
            pose.translate(h[0], HINGE_Y, h[1]);
            pose.mulPose(Axis.XP.rotationDegrees(-100 * (1 - closed)));
            piece("bar_" + bar, near, 0, 0, 0, pose, buf, light);
            pose.popPose();
        }
        String text = d.getString("Text");
        if (text.isEmpty() || !near) return;
        Font font = Minecraft.getInstance().font;
        float s = Math.min(0.03125F, 1.25F / Math.max(1, font.width(text)));
        for (int side = -1; side <= 1; side += 2) {
            pose.pushPose();
            pose.translate(side * FLANK[hull], 0.56F, -0.05F);
            pose.mulPose(Axis.YP.rotationDegrees(side * 90));
            pose.scale(s, -s, s);
            font.drawInBatch(text, -font.width(text) / 2F, -4F, 0xFF000000 | d.getInt("C2"), false, pose.last().pose(), buf, Font.DisplayMode.POLYGON_OFFSET, 0, light);
            pose.popPose();
        }
    }

    /** Wagon tenu en main ou dans l'inventaire : le vrai modèle, aux couleurs du plan. */
    static void item(ItemStack stack, ItemDisplayContext ctx, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        draw(WagonItem.designOf(stack), ((WagonItem) stack.getItem()).head, 1, pose, buf, light, ctx == ItemDisplayContext.GUI ? 1 : 2);
        pose.popPose();
    }
}
