package fr.lapapeterie.parc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.lapapeterie.parc.Parc;
import fr.lapapeterie.parc.coaster.AnchorBlockEntity;
import fr.lapapeterie.parc.coaster.ChainMotorBlock;
import fr.lapapeterie.parc.coaster.CoasterTrain;
import fr.lapapeterie.parc.coaster.Flume;
import fr.lapapeterie.parc.coaster.TrackType;
import net.minecraft.resources.ResourceLocation;
import fr.lapapeterie.parc.coaster.TrackSegment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import com.mojang.math.Axis;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Dessine le tronçon qui part de ce support : deux rails tubulaires, une poutre dessous et des traverses.
 * Couleur unie (texture blanche teintée) : rails et poutre à la couleur du colorant, traverses à la couleur du type de rail.
 */
public class TrackRenderer implements BlockEntityRenderer<AnchorBlockEntity> {
    static final double GAUGE = 0.38, SPINE = AnchorBlockEntity.SPINE, RAIL_R = 0.07, SPINE_R = 0.12, TIE_R = 0.05;

    public TrackRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override public void render(AnchorBlockEntity be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        for (BlockPos to : new BlockPos[] { be.next, be.nextAlt }) {
            TrackSegment seg = TrackSegment.of(be.getLevel(), be.getBlockPos(), to);
            if (seg != null) renderSegment(be, seg, to.equals(be.next), pt, pose, buf);
            if (seg != null && be.chain && to.equals(be.next)) renderWheels(be, seg, pt, pose, buf, light);
        }
    }

    /** Roues dentées des moteurs collés au rail : elles tournent au rythme de la chaîne. */
    void renderWheels(AnchorBlockEntity be, TrackSegment seg, float pt, PoseStack pose, MultiBufferSource buf, int light) {
        var level = be.getLevel();
        var motors = ChainMotorBlock.motors(level, be);
        if (motors.isEmpty()) return;
        double speed = ChainMotorBlock.chainSpeed(level, be);
        Vec3 t = seg.at(0).tangent(), chain = be.railPoint().subtract(be.up().scale(0.1)), origin = Vec3.atLowerCornerOf(be.getBlockPos());
        for (BlockPos m : motors) {
            var face = level.getBlockState(m).getValue(ChainMotorBlock.FACING).getNormal();
            Vec3 y = new Vec3(-face.getX(), -face.getY(), -face.getZ());   // de la chaîne vers le moteur
            Vec3 z = t.subtract(y.scale(t.dot(y)));
            if (z.lengthSqr() < 1e-4) z = be.up().cross(y);
            z = z.normalize();
            Vec3 x = y.cross(z);
            pose.pushPose();
            Vec3 c = chain.add(y.scale(0.3)).subtract(origin);
            pose.translate(c.x, c.y, c.z);
            pose.mulPose(new Quaternionf().setFromNormalized(new Matrix3f((float) x.x, (float) x.y, (float) x.z, (float) y.x, (float) y.y, (float) y.z, (float) z.x, (float) z.y, (float) z.z)));
            pose.mulPose(Axis.XP.rotation((float) ((level.getGameTime() + pt) * speed / 0.3)));
            Minecraft.getInstance().getItemRenderer().renderStatic(new ItemStack(Parc.CHAINE_ROUE), ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY,
                    pose, buf, level, 0);
            pose.popPose();
        }
    }

    void renderSegment(AnchorBlockEntity be, TrackSegment seg, boolean main, float pt, PoseStack pose, MultiBufferSource buf) {
        if (be.type.channel()) { renderFlume(be, seg, pose, buf); return; }
        boolean tow = be.type == TrackType.EAU; // monorail d'eau : une seule poutre, avec sa chaîne de remorquage
        TextureAtlasSprite white = sprite("blanc");
        int rgb = be.color, tie = switch (be.type) {
            case STATION -> 0x2F6FD8;
            case DEPOT -> 0x6E6E73;
            case FREIN -> 0xE8C228;
            default -> shade(rgb, 0.75);
        };
        VertexConsumer vc = buf.getBuffer(RenderType.entitySolid(TextureAtlas.LOCATION_BLOCKS));
        Matrix4f m = pose.last().pose();
        Vec3 origin = Vec3.atLowerCornerOf(be.getBlockPos());
        int lod = lod(seg), n = Math.max(3, (int) Math.ceil(seg.length * 2 / lod));
        TrackSegment.Frame prev = seg.at(0);
        double nextTie = 0;
        for (int i = 1; i <= n; i++) {
            TrackSegment.Frame f = seg.at(seg.length * i / n);
            int l = LevelRenderer.getLightColor(be.getLevel(), BlockPos.containing(f.pos()));
            if (!tow) for (double side : new double[] { -GAUGE, GAUGE })
                tube(vc, m, origin, white, rgb, l, off(prev, side, 0), off(f, side, 0), prev, f, RAIL_R);
            tube(vc, m, origin, white, rgb, l, off(prev, 0, -SPINE), off(f, 0, -SPINE), prev, f, tow ? 0.16 : SPINE_R);
            double s = seg.length * i / n;
            if (s >= nextTie && lod < 4 && !tow) { // traverse : rail gauche ↔ rail droit, et deux jambes vers la poutre
                nextTie = s + 0.8 * lod;
                Vec3 left = off(f, -GAUGE, 0), right = off(f, GAUGE, 0), low = off(f, 0, -SPINE);
                tube(vc, m, origin, white, tie, l, left, right, f, f, TIE_R);
                tube(vc, m, origin, white, tie, l, left, low, f, f, TIE_R);
                tube(vc, m, origin, white, tie, l, right, low, f, f, TIE_R);
            }
            prev = f;
        }
        if (tow) renderChain(be, seg, pt, vc, m, origin, CoasterTrain.TOW_SPEED, -0.26);
        else if (be.chain && main) renderChain(be, seg, pt, vc, m, origin, ChainMotorBlock.chainSpeed(be.getLevel(), be), -0.1);
        // repère vert sur la voie ouverte d'un aiguillage
        if (be.nextAlt != null && seg.b.getBlockPos().equals(be.activeNext()))
            marker(vc, m, origin, seg, Math.min(1, seg.length / 2), be);
        BlockPos in = seg.b.activePrev();
        if (seg.b.prevAlt != null && be.getBlockPos().equals(in)) marker(vc, m, origin, seg, Math.max(seg.length - 1, seg.length / 2), be);
    }

    /** Niveau de détail selon la distance de la caméra : 1 près, 2 à mi-distance, 4 au loin (moins d'échantillons, pas de traverses). */
    static int lod(TrackSegment seg) {
        double d = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(seg.at(seg.length / 2).pos());
        return d < 24 * 24 ? 1 : d < 56 * 56 ? 2 : 4;
    }

    /** Chaîne de montée : maillons entre les rails, qui défilent quand le moteur tourne. */
    static void renderChain(AnchorBlockEntity be, TrackSegment seg, float pt, VertexConsumer vc, Matrix4f m, Vec3 origin, double speed, double dy) {
        TextureAtlasSprite sp = sprite("chaine");
        double shift = ((be.getLevel().getGameTime() + pt) * speed) % 0.5;
        int lod = lod(seg);
        for (double s = shift; s < seg.length; s += 0.25 * lod) {
            TrackSegment.Frame f = seg.at(s), g = seg.at(Math.min(seg.length, s + 0.2));
            int l = LevelRenderer.getLightColor(be.getLevel(), BlockPos.containing(f.pos()));
            tube(vc, m, origin, sp, be.boost ? 0xFFC040 : 0xFFFFFF, l, off(f, 0, dy), off(g, 0, dy), f, g, 0.045);
            if (lod == 1) tube(vc, m, origin, sp, be.boost ? 0xFFC040 : 0xFFFFFF, l, off(f, -0.08, dy - 0.03), off(f, 0.08, dy - 0.03), f, f, 0.03); // dent d'entraînement
        }
    }

    static void marker(VertexConsumer vc, Matrix4f m, Vec3 origin, TrackSegment seg, double s, AnchorBlockEntity be) {
        TrackSegment.Frame f = seg.at(s), g = seg.at(Math.min(seg.length, s + 0.4));
        tube(vc, m, origin, sprite("blanc"), 0x30E060, 0xF000F0, off(f, 0, 0.02), off(g, 0, 0.02), f, g, 0.09);
    }

    static int shade(int rgb, double k) {
        return ((int) ((rgb >> 16 & 255) * k) << 16) | ((int) ((rgb >> 8 & 255) * k) << 8) | (int) ((rgb & 255) * k);
    }

    static Vec3 off(TrackSegment.Frame f, double right, double up) { return f.pos().add(f.right().scale(right)).add(f.up().scale(up)); }

    static TextureAtlasSprite sprite(String name) {
        return Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(Parc.id("block/" + name));
    }

    /** Tube carré de rayon r entre a et b ; la section suit le repère du rail. */
    static void tube(VertexConsumer vc, Matrix4f m, Vec3 origin, TextureAtlasSprite sp, int rgb, int light, Vec3 a, Vec3 b,
                     TrackSegment.Frame fa, TrackSegment.Frame fb, double r) {
        Vec3 axis = b.subtract(a);
        if (axis.lengthSqr() < 1e-6) return;
        Vec3[] ca = corners(fa, axis, r), cb = corners(fb, axis, r);
        for (int k = 0; k < 4; k++) {
            int k2 = (k + 1) % 4;
            Vec3 normal = ca[k].add(ca[k2]).normalize();
            quad(vc, m, origin, sp, rgb, light, normal, a.add(ca[k]), a.add(ca[k2]), b.add(cb[k2]), b.add(cb[k]));
        }
    }

    static Vec3[] corners(TrackSegment.Frame f, Vec3 axis, double r) {
        Vec3 t = axis.normalize();
        Vec3 up = f.up().subtract(t.scale(f.up().dot(t)));
        if (up.lengthSqr() < 1e-6) up = f.right();
        up = up.normalize();
        Vec3 side = t.cross(up);
        return new Vec3[] { up.add(side).scale(r), up.subtract(side).scale(r), up.reverse().subtract(side).scale(r), side.subtract(up).scale(r) };
    }

    /** Glissière d'eau : cuvette en béton clair sur une poutre ; l'eau y coule si une source est posée tout en haut. */
    void renderFlume(AnchorBlockEntity be, TrackSegment seg, PoseStack pose, MultiBufferSource buf) {
        var level = be.getLevel();
        TextureAtlasSprite white = sprite("blanc");
        VertexConsumer vc = buf.getBuffer(RenderType.entitySolid(TextureAtlas.LOCATION_BLOCKS));
        Matrix4f m = pose.last().pose();
        Vec3 origin = Vec3.atLowerCornerOf(be.getBlockPos());
        boolean fed = Flume.fed(level, be); // de l'eau seulement si une source ou un canal rempli la fournit
        int rimRgb = switch (be.type) { case STATION_EAU -> 0x5B9BF0; case DEPOT_EAU -> 0x8E8E95; default -> 0xEEF0F4; };
        VertexConsumer wv = fed ? buf.getBuffer(RenderType.entityTranslucent(TextureAtlas.LOCATION_BLOCKS)) : null;
        TextureAtlasSprite flow = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(new ResourceLocation("minecraft", "block/water_flow"));
        int lod = lod(seg), n = Math.max(3, (int) Math.ceil(seg.length * 2 / lod));
        final double half = 0.78, floor = -0.14, rim = 0.58;
        TrackSegment.Frame prev = seg.at(0);
        double nextRib = 0;
        for (int i = 1; i <= n; i++) {
            TrackSegment.Frame f = seg.at(seg.length * i / n);
            int l = LevelRenderer.getLightColor(level, BlockPos.containing(f.pos()));
            Vec3 up = prev.up();
            dquad(vc, m, origin, white, 0xB4BAC4, l, up, off(prev, -half, floor), off(prev, half, floor), off(f, half, floor), off(f, -half, floor));   // fond
            dquad(vc, m, origin, white, 0xE6E8EC, l, prev.right(), off(prev, -half, floor), off(prev, -half, rim), off(f, -half, rim), off(f, -half, floor)); // parois
            dquad(vc, m, origin, white, 0xE6E8EC, l, prev.right(), off(prev, half, floor), off(prev, half, rim), off(f, half, rim), off(f, half, floor));
            for (double side : new double[] { -half, half }) tube(vc, m, origin, white, rimRgb, l, off(prev, side, rim), off(f, side, rim), prev, f, 0.085); // bord arrondi
            tube(vc, m, origin, white, be.color, l, off(prev, 0, floor - 0.2), off(f, 0, floor - 0.2), prev, f, SPINE_R);                                   // poutre
            double s = seg.length * i / n;
            if (s >= nextRib && lod < 4) {
                nextRib = s + 1.2 * lod;
                Vec3 low = off(f, 0, floor - 0.2);
                tube(vc, m, origin, white, shade(be.color, 0.75), l, off(f, -half, floor), low, f, f, TIE_R);
                tube(vc, m, origin, white, shade(be.color, 0.75), l, off(f, half, floor), low, f, f, TIE_R);
            }
            if (fed) { // eau : la texture d'eau courante vanilla (animée), teintée de bleu, un peu sous le bord
                double wl = 0.1;
                quadA(wv, m, origin, flow, 0x4A86E8, 215, l, up, off(prev, -half + 0.03, wl), off(prev, half - 0.03, wl), off(f, half - 0.03, wl), off(f, -half + 0.03, wl));
                // écume blanche par-dessus, avec une autre partie de la texture : eau vive comme sur la photo
                float[] r = { flow.getU0(), flow.getV0(), (flow.getU0() + flow.getU1()) / 2, (flow.getV0() + flow.getV1()) / 2 };
                quadR(wv, m, origin, r, 0xFFFFFF, 120, l, up, off(prev, -half + 0.03, wl + 0.01), off(prev, half - 0.03, wl + 0.01), off(f, half - 0.03, wl + 0.01), off(f, -half + 0.03, wl + 0.01));
            }
            prev = f;
        }
    }

    /** Quad visible des deux côtés. */
    static void dquad(VertexConsumer vc, Matrix4f m, Vec3 o, TextureAtlasSprite sp, int rgb, int light, Vec3 n, Vec3... v) {
        quadA(vc, m, o, sp, rgb, 255, light, n, v);
        quadA(vc, m, o, sp, rgb, 255, light, n.reverse(), v[0], v[3], v[2], v[1]);
    }

    static void quad(VertexConsumer vc, Matrix4f m, Vec3 o, TextureAtlasSprite sp, int rgb, int light, Vec3 n, Vec3... v) { quadA(vc, m, o, sp, rgb, 255, light, n, v); }

    static void quadA(VertexConsumer vc, Matrix4f m, Vec3 o, TextureAtlasSprite sp, int rgb, int alpha, int light, Vec3 n, Vec3... v) {
        quadR(vc, m, o, new float[] { sp.getU0(), sp.getV0(), sp.getU1(), sp.getV1() }, rgb, alpha, light, n, v);
    }

    /** r = région de texture (u0, v0, u1, v1). */
    static void quadR(VertexConsumer vc, Matrix4f m, Vec3 o, float[] r, int rgb, int alpha, int light, Vec3 n, Vec3... v) {
        float[][] uv = { { r[0], r[1] }, { r[2], r[1] }, { r[2], r[3] }, { r[0], r[3] } };
        for (int i = 0; i < 4; i++) {
            Vec3 p = v[i].subtract(o);
            vc.vertex(m, (float) p.x, (float) p.y, (float) p.z).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, alpha).uv(uv[i][0], uv[i][1])
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal((float) n.x, (float) n.y, (float) n.z).endVertex();
        }
    }

    @Override public boolean shouldRenderOffScreen(AnchorBlockEntity be) { return true; }
    @Override public int getViewDistance() { return 256; }
}
