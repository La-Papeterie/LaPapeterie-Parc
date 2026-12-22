package fr.lapapeterie.parc.coaster;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Hitbox des rails : le tronçon visé par un rayon (œil, direction), tant qu'aucun bloc ne le cache. */
public final class RailPick {
    /** Demi-largeur du rail pour la visée : les deux rails et la poutre tiennent dedans. */
    static final double RADIUS = 0.5;
    public static final double REACH = 6;

    public record Hit(AnchorBlockEntity from, BlockPos to, TrackSegment seg, double dist) {}

    private RailPick() {}

    public static Hit pickFor(Player p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        HitResult block = p.pick(REACH, 1F, false);
        double max = block.getType() == HitResult.Type.MISS ? REACH : Math.min(REACH, block.getLocation().distanceTo(eye));
        return pick(p.level(), eye, look, max);
    }

    public static Hit pick(net.minecraft.world.level.Level level, Vec3 eye, Vec3 dir, double reach) {
        Hit best = null;
        for (AnchorBlockEntity a : AnchorBlockEntity.ALL) {
            if (a.getLevel() != level || a.railPoint().distanceTo(eye) > reach + RailItem.MAX_LENGTH + 2) continue;
            for (BlockPos to : new BlockPos[] { a.next, a.nextAlt }) {
                TrackSegment seg = TrackSegment.of(level, a.getBlockPos(), to);
                if (seg == null) continue;
                // loin du joueur, on avance d'un coup de toute la distance qui reste hors de portée
                double step;
                for (double s = 0; s <= seg.length; s += step) {
                    Vec3 rel = seg.at(s).pos().subtract(eye);
                    step = Math.max(0.4, rel.length() - reach - RADIUS);
                    double t = rel.dot(dir);
                    if (t < 0 || t > reach || rel.subtract(dir.scale(t)).lengthSqr() > RADIUS * RADIUS) continue;
                    if (best == null || t < best.dist) best = new Hit(a, to, seg, t);
                }
            }
        }
        return best;
    }
}
