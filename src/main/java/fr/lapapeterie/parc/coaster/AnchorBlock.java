package fr.lapapeterie.parc.coaster;

import net.minecraft.core.BlockPos;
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
public class AnchorBlock extends BaseEntityBlock {
    static final VoxelShape SHAPE = box(3, 0, 3, 13, 16, 13);
    public AnchorBlock(Properties p) { super(p); }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new AnchorBlockEntity(pos, state); }
    @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }
    @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPE; }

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
