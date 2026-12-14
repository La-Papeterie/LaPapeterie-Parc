package fr.lapapeterie.parc.coaster;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Tronçon de rail A→B : courbe de Bézier cubique, paramétrée par la distance parcourue. */
public final class TrackSegment {
    static final int SAMPLES = 48;
    public final AnchorBlockEntity a, b;
    final Vec3 p0, p1, p2, p3, upA, upB;
    final double[] lengths = new double[SAMPLES + 1];
    public final double length;

    /** Position, direction (vers B) et « haut » du rail en un point. */
    public record Frame(Vec3 pos, Vec3 tangent, Vec3 up) {
        public Vec3 right() { return tangent.cross(up); }
    }

    private TrackSegment(AnchorBlockEntity a, AnchorBlockEntity b) {
        this.a = a; this.b = b;
        p0 = a.railPoint(); p3 = b.railPoint();
        Vec3 ab = p3.subtract(p0);
        Vec3 dA = orient(a.forward(), ab), dB = orient(b.forward(), ab);
        double turn = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, dA.normalize().dot(dB.normalize())))));
        double h = ab.length() * CurveMath.handle(turn);
        p1 = p0.add(dA.scale(h)); p2 = p3.subtract(dB.scale(h));
        upA = a.up(); upB = b.up();
        Vec3 last = p0;
        for (int i = 1; i <= SAMPLES; i++) {
            Vec3 p = point((double) i / SAMPLES);
            lengths[i] = lengths[i - 1] + p.distanceTo(last);
            last = p;
        }
        length = Math.max(lengths[SAMPLES], 0.01);
    }

    /** Direction d'un support, retournée si besoin pour pointer vers l'autre bout du tronçon. */
    static Vec3 orient(Vec3 dir, Vec3 ab) { return dir.dot(ab) < 0 ? dir.reverse() : dir; }

    /** Tronçon entre deux supports reliés (dans le sens from → to), ou null. */
    public static TrackSegment of(Level level, BlockPos from, BlockPos to) {
        if (from == null || to == null || !(level.getBlockEntity(from) instanceof AnchorBlockEntity a)
                || !(to.equals(a.next) || to.equals(a.nextAlt))) return null;
        return level.getBlockEntity(to) instanceof AnchorBlockEntity b ? new TrackSegment(a, b) : null;
    }

    /** Tronçon suivant, par la voie ouverte à l'arrivée. */
    TrackSegment following(Level level) { return of(level, b.getBlockPos(), b.activeNext()); }

    /** Tronçon précédent, par la voie ouverte au départ. */
    TrackSegment preceding(Level level) { return of(level, a.activePrev(), a.getBlockPos()); }

    Vec3 point(double u) {
        double v = 1 - u;
        return p0.scale(v * v * v).add(p1.scale(3 * v * v * u)).add(p2.scale(3 * v * u * u)).add(p3.scale(u * u * u));
    }

    Vec3 derivative(double u) {
        double v = 1 - u;
        return p1.subtract(p0).scale(3 * v * v).add(p2.subtract(p1).scale(6 * v * u)).add(p3.subtract(p2).scale(3 * u * u));
    }

    /** Repère à la distance s (0..length) depuis A. */
    public Frame at(double s) {
        s = Math.max(0, Math.min(length, s));
        int i = 1;
        while (i < SAMPLES && lengths[i] < s) i++;
        double seg = lengths[i] - lengths[i - 1];
        double u = (i - 1 + (seg > 0 ? (s - lengths[i - 1]) / seg : 0)) / SAMPLES;
        Vec3 t = derivative(u);
        t = t.lengthSqr() < 1e-8 ? p3.subtract(p0).normalize() : t.normalize();
        // le « haut » passe en douceur de celui de A à celui de B (supports à 90° max l'un de l'autre)
        Vec3 up = upA.scale(1 - u).add(upB.scale(u));
        up = up.subtract(t.scale(up.dot(t)));
        up = up.lengthSqr() < 1e-6 ? upA : up.normalize();
        return new Frame(point(u), t, up);
    }
}
