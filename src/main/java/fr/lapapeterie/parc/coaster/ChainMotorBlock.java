package fr.lapapeterie.parc.coaster;

import fr.lapapeterie.parc.DecoBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

/**
 * Moteur de chaîne : à poser contre un support dont le tronçon porte une chaîne.
 * Il tourne avec la redstone, ou avec un arbre / rotor Create branché dessus (la vitesse suit les tr/min).
 */
public class ChainMotorBlock extends DecoBlock {
    public ChainMotorBlock(Properties p) { super(p); }

    /** Vitesse de chaîne fournie (blocs/tick), 0 à l'arrêt. */
    public static double speed(Level level, BlockPos pos) {
        float rpm = CreateCompat.rpm(level, pos);
        if (rpm > 0) return Math.max(0.1, Math.min(0.6, rpm / 256.0 * 0.6));
        return level.hasNeighborSignal(pos) ? 0.25 : 0;
    }

    private static AnchorBlockEntity chainedInto(Level level, BlockPos pos, AnchorBlockEntity to) {
        return pos != null && level.getBlockEntity(pos) instanceof AnchorBlockEntity p && p.chain && to.getBlockPos().equals(p.next) ? p : null;
    }

    /** Vitesse de la chaîne qui part de ce support : un moteur collé à un support de la même chaîne l'entraîne. */
    public static double chainSpeed(Level level, AnchorBlockEntity start) {
        double best = 0;
        AnchorBlockEntity a = start;
        // remonte au début de la chaîne puis la parcourt (la chaîne reste sur la voie principale)
        for (int i = 0; i < 64; i++) {
            AnchorBlockEntity p = chainedInto(level, a.prev, a);
            if (p == null) p = chainedInto(level, a.prevAlt, a);
            if (p == null) break;
            a = p;
        }
        for (int i = 0; i < 128 && a != null; i++) {
            for (Direction d : Direction.values()) {
                BlockPos m = a.getBlockPos().relative(d);
                if (level.getBlockState(m).getBlock() instanceof ChainMotorBlock) best = Math.max(best, speed(level, m));
            }
            if (!a.chain) break; // dernier support de la chaîne (son moteur compte aussi)
            a = a.next != null && level.getBlockEntity(a.next) instanceof AnchorBlockEntity n ? n : null;
        }
        return best;
    }
}
