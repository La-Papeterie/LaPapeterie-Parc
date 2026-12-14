package fr.lapapeterie.parc.coaster;

import fr.lapapeterie.parc.Parc;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.function.Consumer;

/** Outil d'inclinaison : clic droit sur un support ouvre une fenêtre (cap, pente, dévers, courbe auto). */
public class InclineToolItem extends Item {
    public static final ResourceLocation PACKET = Parc.id("incliner");
    /** Actions : 0 cap, 1 pente, 2 dévers (pas de 0 = remise à zéro), 3 courbe auto, 4 durée d'arrêt en gare. */
    public static final int AUTO = 3, WAIT = 4;
    /** Remplacé côté client : ce fichier est aussi chargé par le serveur dédié. */
    public static Consumer<BlockPos> openScreen = p -> {};

    public InclineToolItem(Properties p) { super(p); }

    @Override public InteractionResult useOn(UseOnContext ctx) {
        if (!(ctx.getLevel().getBlockEntity(ctx.getClickedPos()) instanceof AnchorBlockEntity)) return InteractionResult.PASS;
        if (ctx.getLevel().isClientSide) openScreen.accept(ctx.getClickedPos());
        return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
    }

    public static void register() {
        ServerPlayNetworking.registerGlobalReceiver(PACKET, (server, player, handler, buf, sender) -> {
            BlockPos pos = buf.readBlockPos();
            int action = buf.readByte(), step = buf.readByte();
            server.execute(() -> {
                Level level = player.level();
                if (!player.mayBuild() || !(player.getMainHandItem().getItem() instanceof InclineToolItem
                        || player.getOffhandItem().getItem() instanceof InclineToolItem)
                        || player.distanceToSqr(pos.getCenter()) > 64 || !level.isLoaded(pos)
                        || !(level.getBlockEntity(pos) instanceof AnchorBlockEntity be)) return;
                float d = Math.max(-15, Math.min(15, step));
                switch (action) {
                    case 0 -> be.setOrientation(be.yaw + d, be.pitch, be.roll);
                    case 1 -> be.setOrientation(be.yaw, d == 0 ? 0 : be.pitch + d, be.roll);
                    case 2 -> be.setOrientation(be.yaw, be.pitch, d == 0 ? 0 : be.roll + d);
                    case AUTO -> autoCurve(be);
                    case WAIT -> { be.wait = (int) Math.max(1, Math.min(120, be.wait + d)); be.sync(); }
                    default -> {}
                }
            });
        });
    }

    /** Réoriente le support en arc de cercle depuis le support précédent (ou, à défaut, le suivant). */
    static void autoCurve(AnchorBlockEntity be) {
        BlockPos other = be.activePrev() != null ? be.activePrev() : be.activeNext();
        if (other == null || !(be.getLevel().getBlockEntity(other) instanceof AnchorBlockEntity o)) return;
        if (other.equals(be.activePrev())) RailItem.follow(be, o, o.getBlockPos(), be.getBlockPos());
        else RailItem.follow(be, o, be.getBlockPos(), o.getBlockPos());
    }

    @Override public void appendHoverText(ItemStack s, Level l, List<Component> tip, TooltipFlag f) {
        tip.add(Component.translatable("outil.lapapeterie_parc.aide_inclinaison").withStyle(ChatFormatting.GRAY));
    }
}
