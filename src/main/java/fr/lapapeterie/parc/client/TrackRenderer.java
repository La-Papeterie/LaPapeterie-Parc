package fr.lapapeterie.parc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.lapapeterie.parc.Parc;
import fr.lapapeterie.parc.coaster.*;
import fr.lapapeterie.parc.coaster.TrackSegment.Frame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

import java.util.Arrays;

/**
 * Dessine le tronçon qui part de ce support : deux rails ronds, une poutre dessous et des traverses en V.
 * La géométrie est calculée une fois, puis gardée tant que le tronçon, sa couleur, son type et son niveau de détail ne changent pas ;
 * chaque image ne fait que renvoyer ces sommets. La lumière est relue toutes les secondes.
 */
public class TrackRenderer implements BlockEntityRenderer<AnchorBlockEntity> {
    static final double GAUGE = 0.38, SPINE = AnchorBlockEntity.SPINE, RAIL_R = 0.07, SPINE_R = 0.13;
    /** Champ de vision de la caméra, noté au début de chaque image (ParcClient). */
    static Frustum frustum;

    public TrackRenderer(BlockEntityRendererProvider.Context ctx) {}

    /** Géométrie gardée d'un tronçon : solide, et eau (translucide). */
    private static final class Cache {
        TrackSegment seg; int key; long lightAt = -1; AABB box;
        final Builder solid = new Builder(), water = new Builder();
    }

    @Override public void render(AnchorBlockEntity be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        if (!(be.renderCache instanceof Cache[])) be.renderCache = new Cache[] { new Cache(), new Cache() };
        Cache[] caches = (Cache[]) be.renderCache;
        BlockPos[] ends = { be.next, be.nextAlt };
        for (int i = 0; i < 2; i++) {
            TrackSegment seg = TrackSegment.of(be.getLevel(), be.getBlockPos(), ends[i]);
            if (seg != null) segment(be, seg, i == 0, caches[i], pt, pose, buf, light);
        }
    }

    private static void segment(AnchorBlockEntity be, TrackSegment seg, boolean main, Cache c, float pt, PoseStack pose, MultiBufferSource buf, int light) {
        var level = be.getLevel();
        if (c.seg != seg) {
            c.seg = seg; c.key = -1;
            c.box = new AABB(seg.at(0).pos(), seg.at(seg.length).pos());
            for (double s = 0; s < seg.length; s += 1) { Vec3 p = seg.at(s).pos(); c.box = c.box.minmax(new AABB(p, p)); }
            c.box = c.box.inflate(1.5);
        }
        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double dx = Math.max(0, Math.max(c.box.minX - cam.x, cam.x - c.box.maxX)), dy = Math.max(0, Math.max(c.box.minY - cam.y, cam.y - c.box.maxY)), dz = Math.max(0, Math.max(c.box.minZ - cam.z, cam.z - c.box.maxZ));
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        // hors champ : rien à dessiner (marge pour les ombres des shaders, qui viennent d'à côté)
        if (dist > 24 && frustum != null && !frustum.isVisible(c.box.inflate(12))) return;
        int lod = dist < 28 ? 0 : dist < 80 ? 1 : 2;
        boolean fed = be.type.channel() && Flume.fed(level, be), openOut = be.nextAlt != null && seg.b.getBlockPos().equals(be.activeNext()),
                openIn = seg.b.prevAlt != null && be.getBlockPos().equals(seg.b.activePrev());
        int key = Arrays.hashCode(new int[] { lod, be.color, be.type.ordinal(), fed ? 1 : 0, openOut ? 1 : 0, openIn ? 1 : 0, be.chain && main ? 1 : 0 }) & Integer.MAX_VALUE;
        long now = level.getGameTime() / 20;
        if (c.key != key) {
            c.key = key; c.lightAt = -1;
            c.solid.reset(); c.water.reset();
            Vec3 o = Vec3.atLowerCornerOf(be.getBlockPos());
            c.solid.origin = c.water.origin = o;
            if (be.type.channel()) flume(c, seg, be, lod, fed); else track(c.solid, seg, be, lod, be.chain && main);
            if (openOut) marker(c.solid, seg, Math.min(1, seg.length / 2));
            if (openIn) marker(c.solid, seg, Math.max(seg.length - 1, seg.length / 2));
        }
        if (c.lightAt != now) { c.lightAt = now; c.solid.relight(level); c.water.relight(level); }
        c.solid.draw(pose, buf.getBuffer(RenderType.entitySolid(TextureAtlas.LOCATION_BLOCKS)));
        if (c.water.quads > 0) c.water.draw(pose, buf.getBuffer(RenderType.entityTranslucent(TextureAtlas.LOCATION_BLOCKS)));
        if (lod == 2) return;
        if (be.type == TrackType.EAU) chain(be, seg, pt, pose, buf, CoasterTrain.TOW_SPEED, -SPINE + 0.19, lod);
        else if (be.chain && main) {
            chain(be, seg, pt, pose, buf, ChainMotorBlock.chainSpeed(level, be), -0.12, lod);
            wheels(be, seg, pt, pose, buf, light);
        }
    }

    // ------------------------------------------------------------------ géométrie fixe

    /** Pas d'échantillonnage le long du rail : court dans les courbes et de près, long en ligne droite et au loin. */
    private static double[] steps(TrackSegment seg, int lod) {
        double turn = 0;
        Frame prev = seg.at(0);
        int probe = Math.max(4, (int) Math.ceil(seg.length));
        for (int i = 1; i <= probe; i++) { Frame f = seg.at(seg.length * i / probe); turn += Math.acos(Math.min(1, f.tangent().dot(prev.tangent()))) + Math.acos(Math.min(1, f.up().dot(prev.up()))); prev = f; }
        int n = (int) Math.ceil(Math.max(seg.length / (lod == 0 ? 1 : lod == 1 ? 3 : 8), Math.toDegrees(turn) / (lod == 0 ? 3.5 : lod == 1 ? 9 : 20)));
        double[] s = new double[Math.max(1, n) + 1];
        for (int i = 0; i < s.length; i++) s[i] = seg.length * i / (s.length - 1);
        return s;
    }

    private static void track(Builder b, TrackSegment seg, AnchorBlockEntity be, int lod, boolean chain) {
        boolean tow = be.type == TrackType.EAU; // monorail d'eau : une seule poutre, avec sa chaîne de remorquage
        int rgb = be.color, tie = switch (be.type) { case STATION -> 0x2F6FD8; case DEPOT -> 0x6E6E73; case FREIN -> 0xE8C228; default -> shade(rgb, 0.82); };
        TextureAtlasSprite metal = sprite("rail_acier");
        double[] s = steps(seg, lod);
        int side = lod == 0 ? 10 : lod == 1 ? 6 : 4;
        if (!tow) for (int k = -1; k <= 1; k += 2) b.pipe(metal, rgb, seg, s, k * GAUGE, 0, RAIL_R, side);
        b.pipe(metal, rgb, seg, s, 0, -SPINE, tow ? 0.17 : SPINE_R, lod == 0 ? 14 : side);
        if (lod < 2) for (double at : new double[] { 0.05, seg.length - 0.05 }) { // brides boulonnées aux deux bouts
            Frame f = seg.at(at);
            b.rod(metal, shade(rgb, 0.9), off(f, 0, -SPINE).subtract(f.tangent().scale(0.045)), off(f, 0, -SPINE).add(f.tangent().scale(0.045)), f, tow ? 0.25 : 0.21, lod == 0 ? 14 : 8, true);
        }
        if (tow || lod == 2) return;
        int n = Math.max(1, (int) Math.round(seg.length / (lod == 0 ? 0.8 : 1.6)));
        for (int i = 0; i < n; i++) { // traverse : deux jambes en V vers la poutre, et une entretoise ; plaque de frein ou de quai
            Frame f = seg.at(seg.length * (i + 0.5) / n);
            Vec3 left = off(f, -GAUGE, -0.02), right = off(f, GAUGE, -0.02), low = off(f, 0, -SPINE + 0.02);
            int m = lod == 0 ? 8 : 4;
            b.rod(metal, tie, left, low, f, 0.042, m, false);
            b.rod(metal, tie, right, low, f, 0.042, m, false);
            b.rod(metal, tie, left, right, f, 0.036, m, false);
            if (be.type == TrackType.FREIN && lod == 0) for (int k = -1; k <= 1; k += 2) // mâchoires de frein entre les rails
                b.box(metal, 0x3A3C42, f, k * 0.07, -0.1, 0.02, 0.09, 0.3);
        }
        if (chain) { // goulotte de la chaîne
            for (int i = 1; i < s.length; i++) {
                Frame p = seg.at(s[i - 1]), q = seg.at(s[i]);
                b.strip(metal, 0x2C2E33, p, q, -0.1, -0.17, 0.1, -0.17);
                b.strip(metal, 0x54575E, p, q, -0.1, -0.06, -0.1, -0.17);
                b.strip(metal, 0x54575E, p, q, 0.1, -0.17, 0.1, -0.06);
            }
        }
    }

    /** Glissière : cuvette en béton aux angles ronds, bord roulé blanc, portée par une poutre ; l'eau y coule si elle est alimentée. */
    private static void flume(Cache c, TrackSegment seg, AnchorBlockEntity be, int lod, boolean fed) {
        Builder b = c.solid;
        TextureAtlasSprite metal = sprite("rail_acier"), concrete = sprite("beton");
        int rim = switch (be.type) { case STATION_EAU -> 0x5B9BF0; case DEPOT_EAU -> 0x8E8E95; default -> 0xF2F3F5; };
        double[] s = steps(seg, lod);
        double[][] in = lod == 2 ? new double[][] { { -0.78, 0.55 }, { -0.7, -0.14 }, { 0.7, -0.14 }, { 0.78, 0.55 } }
                : new double[][] { { -0.78, 0.55 }, { -0.77, 0.1 }, { -0.71, -0.06 }, { -0.56, -0.14 }, { 0, -0.16 }, { 0.56, -0.14 }, { 0.71, -0.06 }, { 0.77, 0.1 }, { 0.78, 0.55 } };
        double[][] ex = { { 0.9, 0.55 }, { 0.9, -0.16 }, { 0.72, -0.28 }, { -0.72, -0.28 }, { -0.9, -0.16 }, { -0.9, 0.55 } };
        for (int i = 1; i < s.length; i++) {
            Frame p = seg.at(s[i - 1]), q = seg.at(s[i]);
            for (int k = 1; k < in.length; k++) b.strip(concrete, 0xFFFFFF, p, q, in[k - 1][0], in[k - 1][1], in[k][0], in[k][1]);
            for (int k = 1; k < ex.length; k++) b.strip(concrete, 0xD8D8D8, p, q, ex[k - 1][0], ex[k - 1][1], ex[k][0], ex[k][1]);
        }
        for (int k = -1; k <= 1; k += 2) b.pipe(metal, rim, seg, s, k * 0.84, 0.56, 0.09, lod == 0 ? 10 : 5);
        b.pipe(metal, be.color, seg, s, 0, -SPINE, SPINE_R, lod == 0 ? 12 : 5);
        if (!fed) return;
        TextureAtlasSprite flow = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(new ResourceLocation("minecraft", "block/water_flow"));
        int blue = BiomeColors.getAverageWaterColor(be.getLevel(), be.getBlockPos());
        int n = Math.max(1, (int) Math.ceil(seg.length / (lod == 2 ? 2 : 1)));
        for (int i = 0; i < n; i++) {
            Frame p = seg.at(seg.length * i / n), q = seg.at(seg.length * (i + 1) / n);
            c.water.strip(flow, blue, p, q, -0.765, 0.1, 0, 0.1);   // la texture coule de V0 vers V1 : de p vers q
            c.water.strip(flow, blue, p, q, 0, 0.1, 0.765, 0.1);
            double steep = Math.abs(p.tangent().y);                 // pente : eau blanche par-dessus
            if (steep > 0.2 && lod < 2) { c.water.strip(flow, 0xFFFFFF, p, q, -0.76, 0.125, 0, 0.13); c.water.strip(flow, 0xFFFFFF, p, q, 0, 0.13, 0.76, 0.125); }
        }
    }

    /** Repère vert sur la voie ouverte d'un aiguillage. */
    private static void marker(Builder b, TrackSegment seg, double s) {
        Frame f = seg.at(s), g = seg.at(Math.min(seg.length, s + 0.4));
        b.rod(sprite("blanc"), 0x30E060, off(f, 0, 0.02), off(g, 0, 0.02), f, 0.08, 6, true);
    }

    // ------------------------------------------------------------------ pièces mobiles

    /** Chaîne : un ruban de maillons entre les rails, qui défile quand elle tourne. */
    private static void chain(AnchorBlockEntity be, TrackSegment seg, float pt, PoseStack pose, MultiBufferSource buf, double speed, double dy, int lod) {
        TextureAtlasSprite sp = sprite("chaine");
        Builder b = SCRATCH;
        b.reset();
        b.origin = Vec3.atLowerCornerOf(be.getBlockPos());
        double step = lod == 0 ? 0.5 : 1, shift = ((be.getLevel().getGameTime() + pt) * speed) % step;
        int rgb = be.boost ? 0xFFC860 : 0xFFFFFF;
        for (double s = shift - step; s < seg.length; s += step) {
            double a = Math.max(0, s), z = Math.min(seg.length, s + step);
            if (z - a < 0.01) continue;
            Frame p = seg.at(a), q = seg.at(z);
            b.strip(sp, rgb, p, q, -0.06, dy, 0.06, dy, (float) ((a - s) / step), (float) ((z - s) / step));
        }
        b.relight(be.getLevel());
        b.draw(pose, buf.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)));
    }

    private static final Builder SCRATCH = new Builder();

    /** Roues dentées des moteurs collés au rail : elles tournent au rythme de la chaîne. */
    private static void wheels(AnchorBlockEntity be, TrackSegment seg, float pt, PoseStack pose, MultiBufferSource buf, int light) {
        var level = be.getLevel();
        var motors = ChainMotorBlock.motors(level, be);
        if (motors.isEmpty()) return;
        double speed = ChainMotorBlock.chainSpeed(level, be);
        Vec3 t = seg.at(0).tangent(), chain = be.railPoint().subtract(be.up().scale(0.1)), origin = Vec3.atLowerCornerOf(be.getBlockPos());
        Mesh wheel = Mesh.get("chaine_roue");
        for (BlockPos m : motors) {
            var face = level.getBlockState(m).getValue(ChainMotorBlock.FACING).getNormal();
            Vec3 y = new Vec3(-face.getX(), -face.getY(), -face.getZ());   // de la chaîne vers le moteur
            Vec3 z = t.subtract(y.scale(t.dot(y)));
            if (z.lengthSqr() < 1e-4) z = be.up().cross(y);
            z = z.normalize();
            Vec3 x = y.cross(z), c = chain.add(y.scale(0.3)).subtract(origin);
            pose.pushPose();
            pose.translate(c.x, c.y, c.z);
            pose.mulPose(new Quaternionf().setFromNormalized(new Matrix3f((float) x.x, (float) x.y, (float) x.z, (float) y.x, (float) y.y, (float) y.z, (float) z.x, (float) z.y, (float) z.z)));
            pose.mulPose(Axis.XP.rotation((float) ((level.getGameTime() + pt) * speed / 0.3 % (2 * Math.PI))));
            pose.translate(-0.5, -0.5, -0.5);
            wheel.draw(pose.last(), buf.getBuffer(RenderType.entityCutoutNoCull(Parc.id("textures/block/chaine_roue.png"))), light);
            pose.popPose();
        }
    }

    // ------------------------------------------------------------------ outils

    static int shade(int rgb, double k) { return (int) ((rgb >> 16 & 255) * k) << 16 | (int) ((rgb >> 8 & 255) * k) << 8 | (int) ((rgb & 255) * k); }

    static Vec3 off(Frame f, double right, double up) { return f.pos().add(f.right().scale(right)).add(f.up().scale(up)); }

    static TextureAtlasSprite sprite(String name) { return Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(Parc.id("block/" + name)); }

    /** Quads en construction, relatifs au support. */
    private static final class Builder {
        Vec3 origin;
        float[] v = new float[32 * 64];
        int[] rgb = new int[64], light = new int[64];
        int quads;

        void reset() { quads = 0; }

        void draw(PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer vc) { Mesh.emit(vc, pose.last(), v, quads * 32, rgb, light, 0); }

        void relight(net.minecraft.world.level.Level level) {
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            long last = Long.MIN_VALUE; int l = 0;
            for (int q = 0; q < quads; q++) { // au milieu du quad, un peu dehors ; les quads voisins partagent souvent le même bloc
                int a = q * 32, c = a + 16;
                p.set(origin.x + (v[a] + v[c]) / 2 + v[a + 5] * 0.15, origin.y + (v[a + 1] + v[c + 1]) / 2 + v[a + 6] * 0.15 + 0.1, origin.z + (v[a + 2] + v[c + 2]) / 2 + v[a + 7] * 0.15);
                if (p.asLong() != last) { last = p.asLong(); l = LevelRenderer.getLightColor(level, p); }
                light[q] = l;
            }
        }

        private int quad(int color) {
            if (quads == rgb.length) { v = Arrays.copyOf(v, v.length * 2); rgb = Arrays.copyOf(rgb, quads * 2); light = Arrays.copyOf(light, quads * 2); }
            rgb[quads] = color;
            return quads++ * 32;
        }

        private void put(int at, Vec3 p, Vec3 n, float u, float w) {
            v[at] = (float) (p.x - origin.x); v[at + 1] = (float) (p.y - origin.y); v[at + 2] = (float) (p.z - origin.z);
            v[at + 3] = u; v[at + 4] = w;
            v[at + 5] = (float) n.x; v[at + 6] = (float) n.y; v[at + 7] = (float) n.z;
        }

        /** Tube rond qui suit le rail à (droite, haut) de son centre ; les normales sont lissées. */
        void pipe(TextureAtlasSprite sp, int color, TrackSegment seg, double[] s, double right, double up, double r, int sides) {
            Vec3[][] ring = new Vec3[s.length][], nor = new Vec3[s.length][];
            for (int i = 0; i < s.length; i++) {
                Frame f = seg.at(s[i]);
                Vec3 c = off(f, right, up), side = f.right();
                ring[i] = new Vec3[sides]; nor[i] = new Vec3[sides];
                for (int k = 0; k < sides; k++) {
                    double a = 2 * Math.PI * (k + 0.5) / sides;
                    nor[i][k] = side.scale(Math.cos(a)).add(f.up().scale(Math.sin(a)));
                    ring[i][k] = c.add(nor[i][k].scale(r));
                }
            }
            for (int i = 1; i < s.length; i++) ring(sp, color, ring[i - 1], ring[i], nor[i - 1], nor[i]);
        }

        private void ring(TextureAtlasSprite sp, int color, Vec3[] a, Vec3[] b, Vec3[] na, Vec3[] nb) {
            int sides = a.length;
            for (int k = 0; k < sides; k++) {
                int j = (k + 1) % sides, at = quad(color);
                float u0 = sp.getU(16F * k / sides), u1 = sp.getU(16F * (k + 1) / sides);
                put(at, a[k], na[k], u0, sp.getV0()); put(at + 8, b[k], nb[k], u0, sp.getV1());
                put(at + 16, b[j], nb[j], u1, sp.getV1()); put(at + 24, a[j], na[j], u1, sp.getV0());
            }
        }

        /** Barre ronde droite entre deux points. */
        void rod(TextureAtlasSprite sp, int color, Vec3 a, Vec3 b, Frame f, double r, int sides, boolean caps) {
            Vec3 t = b.subtract(a).normalize(), x = Math.abs(t.dot(f.up())) < 0.9 ? t.cross(f.up()).normalize() : t.cross(f.tangent()).normalize(), y = x.cross(t);
            Vec3[] ra = new Vec3[sides], rb = new Vec3[sides], n = new Vec3[sides];
            for (int k = 0; k < sides; k++) {
                double g = 2 * Math.PI * k / sides;
                n[k] = x.scale(Math.cos(g)).add(y.scale(Math.sin(g)));
                ra[k] = a.add(n[k].scale(r)); rb[k] = b.add(n[k].scale(r));
            }
            ring(sp, color, ra, rb, n, n);
            if (!caps) return;
            float u = sp.getU(8), w = sp.getV(8);
            for (int k = 0; k + 2 < sides; k += 2) { // chaque bout : éventail de quads, tourné vers l'extérieur
                int k3 = Math.min(k + 3, sides - 1);
                fan(color, t.reverse(), u, w, ra[0], ra[k + 1], ra[k + 2], ra[k3]);
                fan(color, t, u, w, rb[0], rb[k3], rb[k + 2], rb[k + 1]);
            }
        }

        private void fan(int color, Vec3 n, float u, float w, Vec3... p) {
            int at = quad(color);
            for (int i = 0; i < 4; i++) put(at + 8 * i, p[i], n, u, w);
        }

        /** Pavé dans le repère du rail : centre (droite, haut), demi-épaisseur w, demi-hauteur h, longueur le long du rail. */
        void box(TextureAtlasSprite sp, int color, Frame f, double right, double up, double w, double h, double length) {
            Frame p = new Frame(f.pos().subtract(f.tangent().scale(length / 2)), f.tangent(), f.up()), q = new Frame(f.pos().add(f.tangent().scale(length / 2)), f.tangent(), f.up());
            double[][] c = { { right - w, up + h }, { right - w, up - h }, { right + w, up - h }, { right + w, up + h } };
            for (int k = 0; k < 4; k++) { double[] m = c[(k + 1) % 4], n = c[k]; strip(sp, color, p, q, m[0], m[1], n[0], n[1]); }
        }

        void strip(TextureAtlasSprite sp, int color, Frame p, Frame q, double r0, double u0, double r1, double u1) { strip(sp, color, p, q, r0, u0, r1, u1, 0, 1); }

        /** Bande entre deux sections, du point (r0, u0) au point (r1, u1) ; visible du côté « haut » quand r1 > r0. */
        void strip(TextureAtlasSprite sp, int color, Frame p, Frame q, double r0, double u0, double r1, double u1, float v0, float v1) {
            double l = Math.hypot(r1 - r0, u1 - u0), nr = -(u1 - u0) / l, nu = (r1 - r0) / l;
            Vec3 na = p.right().scale(nr).add(p.up().scale(nu)), nb = q.right().scale(nr).add(q.up().scale(nu));
            int at = quad(color);
            float a = sp.getU0(), b = sp.getU1(), c = sp.getV(16 * v0), d = sp.getV(16 * v1);
            put(at, off(p, r0, u0), na, a, c); put(at + 8, off(p, r1, u1), na, b, c);
            put(at + 16, off(q, r1, u1), nb, b, d); put(at + 24, off(q, r0, u0), nb, a, d);
        }
    }

    @Override public boolean shouldRenderOffScreen(AnchorBlockEntity be) { return true; }
    @Override public int getViewDistance() { return 256; }
}
