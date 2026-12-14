package fr.lapapeterie.parc.coaster;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** Chaîne de montée : clic droit sur un support pour en équiper le tronçon qui en part (re-clic : l'enlève). */
public class ChainItem extends Item {
    public ChainItem(Properties p) { super(p); }

    @Override public InteractionResult useOn(UseOnContext ctx) {
        if (!(ctx.getLevel().getBlockEntity(ctx.getClickedPos()) instanceof AnchorBlockEntity be) || be.next == null) return InteractionResult.PASS;
        if (ctx.getLevel().isClientSide) return InteractionResult.SUCCESS;
        be.chain = !be.chain;
        be.sync();
        if (ctx.getPlayer() != null)
            ctx.getPlayer().displayClientMessage(Component.translatable("item.lapapeterie_parc.chaine_montee." + (be.chain ? "posee" : "retiree")), true);
        return InteractionResult.CONSUME;
    }
}
