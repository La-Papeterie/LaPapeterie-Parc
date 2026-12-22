package fr.lapapeterie.parc.coaster;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Tronçon de rail A→B, paramétré par la distance parcourue : courbe de Bézier cubique, ou looping complet
 * (un tour dans le plan vertical, avec un décalage latéral pour que l'entrée et la sortie ne se croisent pas).
 */
public final class TrackSegment {
    static final int SAMPLES = 96;
    /** Distance horizontale minimale (blocs) entre les deux supports d'un looping. */
    public static final double LOOP_MIN = 4;
    public final AnchorBlockEntity a, b;
    final Vec3 p0, p1, p2, p3, upA, upB;
    final double[] lengths = new double[SAMPLES + 1];
    /** Direction et « haut » du rail à chaque échantillon. */
    final Vec3[] tans = new Vec3[SAMPLES + 1], ups = new Vec3[SAMPLES + 1];
    public final double length;
    /** Looping : repère horizontal (avant, côté), paramètres de la courbe x = a·t + r·sin t, y = r·(1 − cos t) + dy·t/2π. */
    private final boolean loop;
    private final Vec3 fwd, side;
    private final double la, lr, ldy, lw;

    /** Position, direction (vers B) et « haut » du rail en un point. */
    public record Frame(Vec3 pos, Vec3 tangent, Vec3 up) {
        public Vec3 right() { return tangent.cross(up); }
    }

    private TrackSegment(AnchorBlockEntity a, AnchorBlockEntity b) {
        this.a = a; this.b = b;
        p0 = a.railPoint(); p3 = b.railPoint();
        Vec3 ab = p3.subtract(p0);
        double flat = Math.hypot(ab.x, ab.z);
        loop = a.loop && b.getBlockPos().equals(a.next) && flat >= LOOP_MIN - 0.01;
        if (loop) {
            fwd = new Vec3(ab.x / flat, 0, ab.z / flat);
            side = fwd.cross(new Vec3(0, 1, 0));
            la = flat / (2 * Math.PI);
            lr = a.loopSize > 0 ? Math.max(a.loopSize, la * 1.2) : Math.max(3, flat * 0.4);
            ldy = ab.y;
            lw = Math.max(3.4, 0.9 * lr);
            p1 = p2 = p0;
            upA = upB = new Vec3(0, 1, 0);
        } else {
            fwd = side = null; la = lr = ldy = lw = 0;
            Vec3 dA = orient(a.forward(), ab), dB = orient(b.forward(), ab);
            double turn = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, dA.normalize().dot(dB.normalize())))));
            double h = ab.length() * CurveMath.handle(turn);
            p1 = p0.add(dA.scale(h)); p2 = p3.subtract(dB.scale(h));
            upA = a.up(); upB = b.up();
        }
        Vec3 last = p0;
        for (int i = 1; i <= SAMPLES; i++) {
            Vec3 p = point((double) i / SAMPLES);
            lengths[i] = lengths[i - 1] + p.distanceTo(last);
            last = p;
        }
        length = Math.max(lengths[SAMPLES], 0.01);
        frames();
    }

    static Vec3 rotate(Vec3 v, Vec3 axis, double angle) {
        return v.scale(Math.cos(angle)).add(axis.cross(v).scale(Math.sin(angle))).add(axis.scale(axis.dot(v) * (1 - Math.cos(angle))));
    }

    /**
     * « Haut » du rail par transport parallèle depuis A (aucun tour sur soi-même inutile), puis la torsion restante
     * est répartie sur toute la longueur pour finir exactement sur le « haut » de B. Marche pour un looping (jusqu'à 180° de torsion).
     */
    private void frames() {
        for (int i = 0; i <= SAMPLES; i++) {
            Vec3 d = derivative((double) i / SAMPLES);
            tans[i] = d.lengthSqr() < 1e-8 ? p3.subtract(p0).normalize() : d.normalize();
        }
        Vec3 u = flat(upA, tans[0]);
        ups[0] = u;
        for (int i = 1; i <= SAMPLES; i++) {
            Vec3 axis = tans[i - 1].cross(tans[i]);
            double s = axis.length();
            if (s > 1e-6) u = rotate(u, axis.scale(1 / s), Math.atan2(s, tans[i - 1].dot(tans[i])));
            ups[i] = u;
        }
        Vec3 target = flat(upB, tans[SAMPLES]);
        double twist = Math.atan2(u.cross(target).dot(tans[SAMPLES]), u.dot(target));
        for (int i = 1; i <= SAMPLES; i++) ups[i] = rotate(ups[i], tans[i], twist * i / SAMPLES);
    }

    /** v privé de sa composante le long de t, normalisé. */
    private static Vec3 flat(Vec3 v, Vec3 t) {
        Vec3 f = v.subtract(t.scale(v.dot(t)));
        if (f.lengthSqr() > 1e-6) return f.normalize();
        Vec3 any = Math.abs(t.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
        return any.subtract(t.scale(any.dot(t))).normalize();
    }

    /** Direction d'un support, retournée si besoin pour pointer vers l'autre bout du tronçon. */
    static Vec3 orient(Vec3 dir, Vec3 ab) { return dir.dot(ab) < 0 ? dir.reverse() : dir; }

    /** Tronçon entre deux supports reliés (dans le sens from → to), ou null. */
    public static TrackSegment of(Level level, BlockPos from, BlockPos to) {
        if (from == null || to == null || !(level.getBlockEntity(from) instanceof AnchorBlockEntity a)
                || !(to.equals(a.next) || to.equals(a.nextAlt))) return null;
        if (!(level.getBlockEntity(to) instanceof AnchorBlockEntity b)) return null;
        // le calcul (échantillonnage de la courbe et du repère) est coûteux : on le garde tant que les deux supports ne changent pas
        Key k = new Key(level.isClientSide, level.dimension(), from.asLong(), to.asLong());
        int sig = signature(a, b);
        TrackSegment c = CACHE.get(k);
        if (c != null && c.a == a && c.b == b && c.sig == sig) return c;
        TrackSegment s = new TrackSegment(a, b);
        s.sig = sig;
        if (CACHE.size() > 8192) CACHE.clear();
        CACHE.put(k, s);
        return s;
    }

    /** Le côté compte : en solo, client et serveur ont chacun leurs supports et s'effaceraient l'un l'autre à chaque tick. */
    private record Key(boolean client, net.minecraft.resources.ResourceKey<Level> dim, long a, long b) {}
    private static final java.util.concurrent.ConcurrentHashMap<Key, TrackSegment> CACHE = new java.util.concurrent.ConcurrentHashMap<>();
    private int sig;

    private static int signature(AnchorBlockEntity a, AnchorBlockEntity b) {
        return java.util.Objects.hash(a.yaw, a.pitch, a.roll, a.loop, a.loopSize, b.getBlockPos().equals(a.next), b.yaw, b.pitch, b.roll);
    }

    /** Tronçon suivant, par la voie ouverte à l'arrivée. */
    TrackSegment following(Level level) { return of(level, b.getBlockPos(), b.activeNext()); }

    /** Tronçon précédent, par la voie ouverte au départ. */
    TrackSegment preceding(Level level) { return of(level, a.activePrev(), a.getBlockPos()); }

    /** Décalage latéral du looping : nul à l'entrée et à la sortie, opposé aux deux passages du croisement. */
    private static double drift(double th) { double s = Math.sin(th / 2); return Math.sin(th) * s * s; }

    private static double driftSlope(double th) { double s = Math.sin(th / 2); return Math.cos(th) * s * s + Math.sin(th) * Math.sin(th) / 2; }

    Vec3 point(double u) {
        if (loop) {
            double th = 2 * Math.PI * u;
            return p0.add(fwd.scale(la * th + lr * Math.sin(th))).add(0, lr * (1 - Math.cos(th)) + ldy * u, 0).add(side.scale(lw * drift(th)));
        }
        double v = 1 - u;
        return p0.scale(v * v * v).add(p1.scale(3 * v * v * u)).add(p2.scale(3 * v * u * u)).add(p3.scale(u * u * u));
    }

    Vec3 derivative(double u) {
        if (loop) {
            double th = 2 * Math.PI * u;
            return fwd.scale(la + lr * Math.cos(th)).add(0, lr * Math.sin(th) + ldy / (2 * Math.PI), 0).add(side.scale(lw * driftSlope(th))).scale(2 * Math.PI);
        }
        double v = 1 - u;
        return p1.subtract(p0).scale(3 * v * v).add(p2.subtract(p1).scale(6 * v * u)).add(p3.subtract(p2).scale(3 * u * u));
    }

    /** Repère à la distance s (0..length) depuis A. */
    public Frame at(double s) {
        s = Math.max(0, Math.min(length, s));
        int i = java.util.Arrays.binarySearch(lengths, s);
        i = Math.max(1, Math.min(SAMPLES, i < 0 ? -i - 1 : i));
        double seg = lengths[i] - lengths[i - 1];
        double f = seg > 0 ? (s - lengths[i - 1]) / seg : 0, u = (i - 1 + f) / SAMPLES;
        Vec3 t = tans[i - 1].lerp(tans[i], f).normalize();
        Vec3 up = flat(ups[i - 1].lerp(ups[i], f), t);
        return new Frame(point(u), t, up);
    }
}
