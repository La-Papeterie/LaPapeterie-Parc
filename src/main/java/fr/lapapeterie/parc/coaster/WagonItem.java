package fr.lapapeterie.parc.coaster;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Wagon (de tête ou normal) : clic droit sur un support dont le rail est un rail de dépôt.
 * Le premier wagon crée un train ; les suivants s'accrochent à l'arrière du train arrêté au dépôt.
 */
public class WagonItem extends Item {
    public final boolean head, custom;

    public WagonItem(boolean head, Properties p) { this(head, false, p); }

    public WagonItem(boolean head, boolean custom, Properties p) { super(p); this.head = head; this.custom = custom; }

    /** Plan du wagon personnalisé porté par l'objet (null pour un wagon d'origine). */
    public static net.minecraft.nbt.CompoundTag designOf(ItemStack s) {
        return s.getItem() instanceof WagonItem w && w.custom ? s.getTagElement("Design") != null ? WagonDesign.sanitize(s.getTagElement("Design")) : WagonDesign.defaults() : null;
    }

    public char code() { return head ? CoasterTrain.HEAD : CoasterTrain.CAR; }

    @Override public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        Player player = ctx.getPlayer();
        if (!(level.getBlockEntity(ctx.getClickedPos()) instanceof AnchorBlockEntity be)) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (be.next == null || !be.type.isDepot()) {
            if (player != null) player.displayClientMessage(Component.translatable("item.lapapeterie_parc.wagon.depot"), true);
            return InteractionResult.FAIL;
        }
        CoasterTrain train = level.getEntitiesOfClass(CoasterTrain.class, new AABB(be.getBlockPos()).inflate(24), CoasterTrain::inDepot)
                .stream().findFirst().orElse(null);
        if (train == null) level.addFreshEntity(new CoasterTrain(level, be.getBlockPos(), CoasterTrain.SPACING / 2, String.valueOf(code()), designOf(ctx.getItemInHand())));
        else if (!train.addCar(code(), designOf(ctx.getItemInHand()))) {
            if (player != null) player.displayClientMessage(Component.translatable("item.lapapeterie_parc.wagon.plein"), true);
            return InteractionResult.FAIL;
        }
        if (player == null || !player.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }

    @Override public void appendHoverText(ItemStack s, Level l, List<Component> tip, TooltipFlag f) {
        tip.add(Component.translatable("item.lapapeterie_parc.wagon.aide").withStyle(ChatFormatting.GRAY));
        var d = designOf(s);
        if (d != null && !d.getString("Text").isEmpty()) tip.add(Component.literal(d.getString("Text")).withStyle(ChatFormatting.GOLD));
    }
}
