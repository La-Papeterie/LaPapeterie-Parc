package fr.lapapeterie.parc.coaster;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

/**
 * Moteur de chaîne : à poser contre le bloc du rail (à côté, dessus ou dessous), face au rail ; sa roue dentée engrène la chaîne.
 * Il tourne avec la redstone, ou avec un arbre / rotor Create branché dessus (la vitesse suit les tr/min).
 */
public class ChainMotorBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    /** Moteur posé à côté du pilier d'un support : un bras monte jusqu'à la chaîne, un bloc plus haut. */
    public static final BooleanProperty HIGH = BooleanProperty.create("high");

    public ChainMotorBlock(Properties p) { super(p); registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HIGH, false)); }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, HIGH); }

    /** Orienté vers le rail voisin s'il y en a un, sinon vers le bloc contre lequel on le pose. */
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        for (Direction d : Direction.values())
            if (isRailBlock(ctx.getLevel(), ctx.getClickedPos().relative(d))) return defaultBlockState().setValue(FACING, d);
        for (Direction d : Direction.Plane.HORIZONTAL)
            if (isPillar(ctx.getLevel(), ctx.getClickedPos().relative(d))) return defaultBlockState().setValue(FACING, d).setValue(HIGH, true);
        return defaultBlockState().setValue(FACING, ctx.getClickedFace().getOpposite());
    }

    /** Ce bloc contient-il le point d'un rail avec chaîne ? (le support est dessous, ou c'est une attache) */
    static boolean isRailBlock(Level level, BlockPos n) {
        for (BlockPos c : new BlockPos[] { n, n.below() })
            if (level.getBlockEntity(c) instanceof AnchorBlockEntity a && a.railBlock().equals(n)) return true;
        return false;
    }

    /** Support classique dont le rail passe un bloc au-dessus. */
    static boolean isPillar(Level level, BlockPos n) {
        return level.getBlockEntity(n) instanceof AnchorBlockEntity a && a.railBlock().equals(n.above());
    }

    /** Vitesse de chaîne fournie (blocs/tick), 0 à l'arrêt. */
    public static double speed(Level level, BlockPos pos) {
        float rpm = CreateCompat.rpm(level, pos);
        if (rpm > 0) return Math.max(0.1, Math.min(0.6, rpm / 256.0 * 0.6));
        return level.hasNeighborSignal(pos) ? 0.25 : 0;
    }

    /** Moteurs collés au bloc du rail de ce support. */
    public static java.util.List<BlockPos> motors(Level level, AnchorBlockEntity a) {
        var out = new java.util.ArrayList<BlockPos>();
        for (Direction d : Direction.values()) {
            BlockPos m = a.railBlock().relative(d);
            BlockState s = level.getBlockState(m);
            if (s.getBlock() instanceof ChainMotorBlock && !s.getValue(HIGH)) out.add(m);
        }
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos m = a.getBlockPos().relative(d);
            BlockState s = level.getBlockState(m);
            if (s.getBlock() instanceof ChainMotorBlock && s.getValue(HIGH) && s.getValue(FACING) == d.getOpposite() && !a.railBlock().equals(a.getBlockPos())) out.add(m);
        }
        return out;
    }

    private static AnchorBlockEntity chainedInto(Level level, BlockPos pos, AnchorBlockEntity to) {
        return pos != null && level.getBlockEntity(pos) instanceof AnchorBlockEntity p && p.chain && to.getBlockPos().equals(p.next) ? p : null;
    }

    /** Vitesse de la chaîne qui part de ce support : un moteur collé à un support de la même chaîne l'entraîne. */
    public static double chainSpeed(Level level, AnchorBlockEntity start) {
        // parcourir toute la chaîne pour chaque support, à chaque image, coûte cher : un résultat par support et par tick
        long key = start.getBlockPos().asLong() * 2 + (level.isClientSide ? 1 : 0), now = level.getGameTime();
        double[] c = SPEEDS.get(key);
        if (c != null && c[0] == now) return c[1];
        double v = computeChainSpeed(level, start);
        if (SPEEDS.size() > 4096) SPEEDS.clear();
        SPEEDS.put(key, new double[] { now, v });
        return v;
    }

    private static final java.util.concurrent.ConcurrentHashMap<Long, double[]> SPEEDS = new java.util.concurrent.ConcurrentHashMap<>();

    private static double computeChainSpeed(Level level, AnchorBlockEntity start) {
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
            for (BlockPos m : motors(level, a)) best = Math.max(best, speed(level, m));
            if (!a.chain) break; // dernier support de la chaîne (son moteur compte aussi)
            a = a.next != null && level.getBlockEntity(a.next) instanceof AnchorBlockEntity n ? n : null;
        }
        return best;
    }
}
