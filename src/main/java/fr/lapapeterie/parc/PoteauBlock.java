package fr.lapapeterie.parc;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Pilier en tube d'acier : une bride boulonnée apparaît à chaque bout qui ne continue pas. Se pose dans l'eau sans la chasser. */
public class PoteauBlock extends RotatedPillarBlock implements SimpleWaterloggedBlock {
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED, BAS = BooleanProperty.create("bas"), HAUT = BooleanProperty.create("haut");
    private static final VoxelShape X = box(0, 3, 3, 16, 13, 13), Y = box(3, 0, 3, 13, 16, 13), Z = box(3, 3, 0, 13, 13, 16);

    public PoteauBlock(Properties p) { super(p); registerDefaultState(defaultBlockState().setValue(WATERLOGGED, false).setValue(BAS, false).setValue(HAUT, false)); }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { super.createBlockStateDefinition(b); b.add(WATERLOGGED, BAS, HAUT); }

    @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return switch (s.getValue(AXIS)) { case X -> X; case Y -> Y; case Z -> Z; }; }

    /** Sens du haut du modèle une fois couché (rotation des blockstates). */
    private static Direction top(BlockState s) { return switch (s.getValue(AXIS)) { case X -> Direction.EAST; case Y -> Direction.UP; case Z -> Direction.NORTH; }; }

    /** Le tube continue-t-il dans ce bloc voisin ? */
    public static boolean continues(BlockState n, Direction d) {
        return n.getBlock() instanceof PoteauBlock && n.getValue(AXIS) == d.getAxis() || d.getAxis() == Direction.Axis.Y && n.is(Parc.SUPPORT);
    }

    private static BlockState brides(BlockState s, LevelAccessor l, BlockPos p) {
        Direction t = top(s), b = t.getOpposite();
        return s.setValue(HAUT, !continues(l.getBlockState(p.relative(t)), t)).setValue(BAS, !continues(l.getBlockState(p.relative(b)), b));
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState s = super.getStateForPlacement(ctx).setValue(WATERLOGGED, ctx.getLevel().getFluidState(ctx.getClickedPos()).getType() == Fluids.WATER);
        return brides(s, ctx.getLevel(), ctx.getClickedPos());
    }

    @Override public FluidState getFluidState(BlockState s) { return s.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(s); }

    @Override public BlockState updateShape(BlockState s, Direction d, BlockState n, LevelAccessor level, BlockPos pos, BlockPos np) {
        if (s.getValue(WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return brides(super.updateShape(s, d, n, level, pos, np), level, pos);
    }
}
