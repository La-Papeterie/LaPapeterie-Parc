package fr.lapapeterie.parc.coaster;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Support de rail : un point du circuit, avec son orientation (cap, pente, dévers). Le tronçon qui en part a un type et une couleur. */
public class AnchorBlock extends BaseEntityBlock implements SimpleWaterloggedBlock {
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED, BAS = fr.lapapeterie.parc.PoteauBlock.BAS;
    static final VoxelShape SHAPE = box(3, 0, 3, 13, 16, 13), CLAMP_SHAPE = box(4, 4, 4, 12, 12, 12);
    /** Collier : le rail passe au centre du bloc (sinon un bloc au-dessus du support). */
    public final boolean clamp;

    public AnchorBlock(Properties p) { this(p, false); }

    public AnchorBlock(Properties p, boolean clamp) { super(p); this.clamp = clamp; registerDefaultState(defaultBlockState().setValue(WATERLOGGED, false).setValue(BAS, false)); }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> b) { b.add(WATERLOGGED, BAS); }

    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return bride(defaultBlockState().setValue(WATERLOGGED, ctx.getLevel().getFluidState(ctx.getClickedPos()).getType() == Fluids.WATER), ctx.getLevel(), ctx.getClickedPos());
    }

    @Override public FluidState getFluidState(BlockState s) { return s.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(s); }

    @Override public BlockState updateShape(BlockState s, Direction d, BlockState n, LevelAccessor level, BlockPos pos, BlockPos np) {
        if (s.getValue(WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return bride(super.updateShape(s, d, n, level, pos, np), level, pos);
    }

    /** Bride au pied du support, sauf s'il est posé sur un pilier. */
    private static BlockState bride(BlockState s, LevelAccessor level, BlockPos pos) {
        return s.setValue(BAS, !fr.lapapeterie.parc.PoteauBlock.continues(level.getBlockState(pos.below()), Direction.DOWN));
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new AnchorBlockEntity(pos, state); }
    @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }
    @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return clamp ? CLAMP_SHAPE : SHAPE; }

    /** Colorant : colore le rail qui part de ce support. Main vide : bascule l'aiguillage (accroupi : côté arrivée). */
    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof AnchorBlockEntity be)) return InteractionResult.PASS;
        if (player.getItemInHand(hand).isEmpty()) {
            boolean out = be.nextAlt != null && (!player.isShiftKeyDown() || be.prevAlt == null);
            if (!out && be.prevAlt == null) return InteractionResult.PASS;
            if (!level.isClientSide) {
                if (out) be.altOut = !be.altOut; else be.altIn = !be.altIn;
                be.sync();
                String way = (out ? be.altOut : be.altIn) ? "deviation" : "principale";
                player.displayClientMessage(Component.translatable("outil.lapapeterie_parc.aiguillage_" + way), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!(player.getItemInHand(hand).getItem() instanceof DyeItem dye)) return InteractionResult.PASS;
        if (!level.isClientSide) {
            float[] c = dye.getDyeColor().getTextureDiffuseColors();
            be.color = ((int) (c[0] * 255) << 16) | ((int) (c[1] * 255) << 8) | (int) (c[2] * 255);
            be.sync();
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        // le rail part dans la direction où regarde le joueur, arrondie à 15°
        if (placer != null && level.getBlockEntity(pos) instanceof AnchorBlockEntity be)
            be.setOrientation(Math.round(placer.getYRot() / 15F) * 15F, 0, 0);
    }

    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof AnchorBlockEntity be) be.disconnectAll();
        super.onRemove(state, level, pos, newState, moved);
    }

    public static boolean isPowered(Level level, BlockPos pos) { return level.hasNeighborSignal(pos); }
}
