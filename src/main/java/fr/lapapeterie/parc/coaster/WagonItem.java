package fr.lapapeterie.parc.coaster;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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
    public final boolean head;

    public WagonItem(boolean head, Properties p) { super(p); this.head = head; }

    /** Plan du wagon porté par l'objet (le plan par défaut pour un wagon d'origine). */
    public static net.minecraft.nbt.CompoundTag designOf(ItemStack s) {
        return s.getTagElement("Design") != null ? WagonDesign.sanitize(s.getTagElement("Design")) : WagonDesign.DEFAUT;
    }

    public char code() { return head ? CoasterTrain.HEAD : CoasterTrain.CAR; }

    @Override public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        Player player = ctx.getPlayer();
        if (!(level.getBlockEntity(ctx.getClickedPos()) instanceof AnchorBlockEntity be)) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        return place(be, player, ctx.getItemInHand());
    }

    /** Pose le wagon sur le dépôt de ce support : le tronçon qui en part, ou à défaut celui qui y arrive. */
    static InteractionResult place(AnchorBlockEntity be, Player player, ItemStack stack) {
        Level level = be.getLevel();
        if ((be.next == null || !be.type.isDepot()) && be.prev != null && level.getBlockEntity(be.prev) instanceof AnchorBlockEntity p && p.next != null) be = p;
        if (be.next == null || !be.type.isDepot()) return fail(player, "depot");
        BlockPos pos = be.getBlockPos();
        AnchorBlockEntity depot = be;
        CoasterTrain train = level.getEntitiesOfClass(CoasterTrain.class, new AABB(pos).inflate(24), t -> t.inDepot(depot)).stream().findFirst().orElse(null);
        if (train != null) return attach(train, player, stack);
        level.addFreshEntity(new CoasterTrain(level, pos, CoasterTrain.SPACING / 2, String.valueOf(((WagonItem) stack.getItem()).code()), stack.getTagElement("Design") == null ? null : designOf(stack)));
        return used(player, stack);
    }

    /** Accroche le wagon à l'arrière d'un train arrêté au dépôt. */
    static InteractionResult attach(CoasterTrain train, Player player, ItemStack stack) {
        if (!train.inDepot(null)) return fail(player, "depot");
        if (!train.addCar(((WagonItem) stack.getItem()).code(), stack.getTagElement("Design") == null ? null : designOf(stack))) return fail(player, "plein");
        return used(player, stack);
    }

    private static InteractionResult used(Player player, ItemStack stack) {
        if (player == null || !player.getAbilities().instabuild) stack.shrink(1);
        return InteractionResult.CONSUME;
    }

    private static InteractionResult fail(Player player, String why) {
        if (player != null) player.displayClientMessage(Component.translatable("item.lapapeterie_parc.wagon." + why), true);
        return InteractionResult.FAIL;
    }

    @Override public void appendHoverText(ItemStack s, Level l, List<Component> tip, TooltipFlag f) {
        tip.add(Component.translatable("item.lapapeterie_parc.wagon.aide").withStyle(ChatFormatting.GRAY));
        var d = designOf(s);
        if (!d.getString("Text").isEmpty()) tip.add(Component.literal(d.getString("Text")).withStyle(ChatFormatting.GOLD));
    }
}
