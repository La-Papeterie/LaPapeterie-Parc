package fr.lapapeterie.parc.coaster;

import fr.lapapeterie.parc.DecoBlock;
import fr.lapapeterie.parc.Parc;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;
import java.util.function.Consumer;

/** Pupitre : ouvre une fenêtre qui commande les trains proches (départ, mode manuel, arrêt d'urgence). */
public class ControlPanelBlock extends DecoBlock {
    public static final ResourceLocation PACKET = Parc.id("pupitre");
    public static final int RANGE = 128;
    /** Remplacé côté client. */
    public static Consumer<BlockPos> openScreen = p -> {};

    public ControlPanelBlock(Properties p) { super(p); }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) openScreen.accept(pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static void register() {
        ServerPlayNetworking.registerGlobalReceiver(PACKET, (server, player, handler, buf, sender) -> {
            BlockPos pos = buf.readBlockPos();
            int action = buf.readByte();
            server.execute(() -> {
                Level level = player.level();
                if (player.isSpectator() || player.distanceToSqr(pos.getCenter()) > 64 || !level.isLoaded(pos)
                        || !(level.getBlockState(pos).getBlock() instanceof ControlPanelBlock)) return;
                List<CoasterTrain> trains = level.getEntitiesOfClass(CoasterTrain.class, new AABB(pos).inflate(RANGE));
                boolean manual = trains.stream().noneMatch(CoasterTrain::manual), stop = trains.stream().noneMatch(CoasterTrain::stopped);
                boolean done = !trains.isEmpty();
                switch (action) {
                    case 0 -> done = trains.stream().filter(CoasterTrain::dispatch).count() > 0;
                    case 1 -> trains.forEach(t -> t.setManual(manual));
                    case 2 -> trains.forEach(t -> t.setStopped(stop));
                    case 3 -> done = trains.stream().filter(CoasterTrain::recall).count() > 0;
                    default -> { return; }
                }
                level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.6F, done ? 0.8F : 0.5F);
                if (action == 0) player.displayClientMessage(Component.translatable("block.lapapeterie_parc.pupitre." + (done ? "depart" : "aucun")), true);
                if (action == 3) player.displayClientMessage(Component.translatable("block.lapapeterie_parc.pupitre." + (done ? "rappel" : "sans_train")), true);
            });
        });
    }
}
