package fr.lapapeterie.parc.coaster;

import fr.lapapeterie.parc.DecoBlock;
import fr.lapapeterie.parc.Parc;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.function.Consumer;

/** Atelier : clic droit ouvre l'éditeur de wagon ; « fabriquer » donne un wagon personnalisé (tête ou normal). */
public class AtelierBlock extends DecoBlock {
    public static final ResourceLocation PACKET = Parc.id("atelier");
    /** Remplacé côté client. */
    public static Consumer<BlockPos> openScreen = p -> {};

    public AtelierBlock(Properties p) { super(p); }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) openScreen.accept(pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static void register() {
        ServerPlayNetworking.registerGlobalReceiver(PACKET, (server, player, handler, buf, sender) -> {
            BlockPos pos = buf.readBlockPos();
            boolean head = buf.readBoolean();
            CompoundTag design = buf.readNbt();
            server.execute(() -> {
                Level level = player.level();
                if (design == null || player.isSpectator() || player.distanceToSqr(pos.getCenter()) > 64 || !level.isLoaded(pos)
                        || !(level.getBlockState(pos).getBlock() instanceof AtelierBlock)) return;
                ItemStack stack = new ItemStack(head ? Parc.WAGON_PERSO_TETE : Parc.WAGON_PERSO);
                stack.getOrCreateTag().put("Design", WagonDesign.sanitize(design));
                if (!player.getInventory().add(stack)) player.drop(stack, false);
                player.displayClientMessage(Component.translatable("atelier.lapapeterie_parc.fait"), true);
            });
        });
    }
}
