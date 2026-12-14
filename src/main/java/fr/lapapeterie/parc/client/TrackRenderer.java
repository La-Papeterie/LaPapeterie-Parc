package fr.lapapeterie.parc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.lapapeterie.parc.Parc;
import fr.lapapeterie.parc.coaster.AnchorBlockEntity;
import fr.lapapeterie.parc.coaster.ChainMotorBlock;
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
import org.joml.Matrix4f;

/**
 * Dessine le tronçon qui part de ce support : deux rails tubulaires, une poutre dessous et des traverses.
 * Couleur unie (texture blanche teintée) : rails et poutre à la couleur du colorant, traverses à la couleur du type de rail.
 */
public class TrackRenderer implements BlockEntityRenderer<AnchorBlockEntity> {
    static final double GAUGE = 0.38, SPINE = 0.42, RAIL_R = 0.07, SPINE_R = 0.12, TIE_R = 0.05;

    public TrackRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override public void render(AnchorBlockEntity be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        for (BlockPos to : new BlockPos[] { be.next, be.nextAlt }) {
            TrackSegment seg = TrackSegment.of(be.getLevel(), be.getBlockPos(), to);
            if (seg != null) renderSegment(be, seg, to.equals(be.next), pt, pose, buf);
        }
    }

    void renderSegment(AnchorBlockEntity be, TrackSegment seg, boolean main, float pt, PoseStack pose, MultiBufferSource buf) {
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
        int n = Math.max(4, (int) Math.ceil(seg.length * 2));
        TrackSegment.Frame prev = seg.at(0);
        double nextTie = 0;
        for (int i = 1; i <= n; i++) {
            TrackSegment.Frame f = seg.at(seg.length * i / n);
            int l = LevelRenderer.getLightColor(be.getLevel(), BlockPos.containing(f.pos()));
            for (double side : new double[] { -GAUGE, GAUGE })
                tube(vc, m, origin, white, rgb, l, off(prev, side, 0), off(f, side, 0), prev, f, RAIL_R);
            tube(vc, m, origin, white, rgb, l, off(prev, 0, -SPINE), off(f, 0, -SPINE), prev, f, SPINE_R);
            double s = seg.length * i / n;
            if (s >= nextTie) { // traverse : rail gauche ↔ rail droit, et deux jambes vers la poutre
                nextTie = s + 0.8;
                Vec3 left = off(f, -GAUGE, 0), right = off(f, GAUGE, 0), low = off(f, 0, -SPINE);
                tube(vc, m, origin, white, tie, l, left, right, f, f, TIE_R);
                tube(vc, m, origin, white, tie, l, left, low, f, f, TIE_R);
                tube(vc, m, origin, white, tie, l, right, low, f, f, TIE_R);
            }
            prev = f;
        }
        if (be.chain && main) renderChain(be, seg, pt, vc, m, origin);
        // repère vert sur la voie ouverte d'un aiguillage
        if (be.nextAlt != null && seg.b.getBlockPos().equals(be.activeNext()))
            marker(vc, m, origin, seg, Math.min(1, seg.length / 2), be);
        BlockPos in = seg.b.activePrev();
        if (seg.b.prevAlt != null && be.getBlockPos().equals(in)) marker(vc, m, origin, seg, Math.max(seg.length - 1, seg.length / 2), be);
    }

    /** Chaîne de montée : maillons entre les rails, qui défilent quand le moteur tourne. */
    static void renderChain(AnchorBlockEntity be, TrackSegment seg, float pt, VertexConsumer vc, Matrix4f m, Vec3 origin) {
        TextureAtlasSprite sp = sprite("chaine");
        double speed = ChainMotorBlock.chainSpeed(be.getLevel(), be);
        double shift = ((be.getLevel().getGameTime() + pt) * speed) % 0.5;
        for (double s = shift; s < seg.length; s += 0.25) {
            TrackSegment.Frame f = seg.at(s), g = seg.at(Math.min(seg.length, s + 0.2));
            int l = LevelRenderer.getLightColor(be.getLevel(), BlockPos.containing(f.pos()));
            tube(vc, m, origin, sp, 0xFFFFFF, l, off(f, 0, -0.1), off(g, 0, -0.1), f, g, 0.045);
            tube(vc, m, origin, sp, 0xFFFFFF, l, off(f, -0.08, -0.13), off(f, 0.08, -0.13), f, f, 0.03); // dent d'entraînement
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

    static void quad(VertexConsumer vc, Matrix4f m, Vec3 o, TextureAtlasSprite sp, int rgb, int light, Vec3 n, Vec3... v) {
        float[][] uv = { { sp.getU0(), sp.getV0() }, { sp.getU1(), sp.getV0() }, { sp.getU1(), sp.getV1() }, { sp.getU0(), sp.getV1() } };
        for (int i = 0; i < 4; i++) {
            Vec3 p = v[i].subtract(o);
            vc.vertex(m, (float) p.x, (float) p.y, (float) p.z).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 255).uv(uv[i][0], uv[i][1])
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal((float) n.x, (float) n.y, (float) n.z).endVertex();
        }
    }

    @Override public boolean shouldRenderOffScreen(AnchorBlockEntity be) { return true; }
    @Override public int getViewDistance() { return 256; }
}
