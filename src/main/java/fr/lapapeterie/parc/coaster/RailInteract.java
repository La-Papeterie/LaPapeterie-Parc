package fr.lapapeterie.parc.coaster;

import fr.lapapeterie.parc.Parc;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeItem;

/** Clic droit sur un rail visé : colorant = colore le tronçon, wagon = le pose, rail + accroupi = coupe le tronçon. Le serveur refait la visée lui-même. */
public final class RailInteract {
    public static final ResourceLocation PACKET = Parc.id("rail");

    private RailInteract() {}

    public static void register() {
        ServerPlayNetworking.registerGlobalReceiver(PACKET, (server, player, handler, buf, sender) -> {
            int action = buf.readByte();
            server.execute(() -> {
                if (player.isSpectator() || !player.mayBuild()) return;
                RailPick.Hit h = RailPick.pickFor(player);
                if (h == null) return;
                if (action == 0) {
                    for (InteractionHand hand : InteractionHand.values()) {
                        if (!(player.getItemInHand(hand).getItem() instanceof DyeItem dye)) continue;
                        float[] c = dye.getDyeColor().getTextureDiffuseColors();
                        h.from().color = ((int) (c[0] * 255) << 16) | ((int) (c[1] * 255) << 8) | (int) (c[2] * 255);
                        h.from().sync();
                        return;
                    }
                } else if (action == 2) {
                    for (InteractionHand hand : InteractionHand.values())
                        if (player.getItemInHand(hand).getItem() instanceof WagonItem) { WagonItem.place(h.from(), player, player.getItemInHand(hand)); return; }
                } else if (player.isShiftKeyDown() && (player.getMainHandItem().getItem() instanceof RailItem || player.getOffhandItem().getItem() instanceof RailItem)) {
                    h.from().disconnect(h.to());
                    h.from().sync();
                    player.displayClientMessage(Component.translatable("outil.lapapeterie_parc.coupe"), true);
                }
            });
        });
    }
}
