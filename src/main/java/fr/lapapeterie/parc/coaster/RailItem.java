package fr.lapapeterie.parc.coaster;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Rail (parcours, station, dépôt ou frein) : clic droit sur un support puis sur le suivant = tronçon droit de ce type.
 * Accroupi + clic droit sur un support = couper ses rails.
 */
public class RailItem extends Item {
    public static final int MAX_LENGTH = 44;
    /** Angle maximal entre le rail fixe et la corde vers le support suivant (l'arc tourne alors de deux fois plus). */
    static final double MAX_TURN = 92;

    final TrackType type;

    public RailItem(TrackType type, Properties p) { super(p); this.type = type; }

    @Override public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        Player player = ctx.getPlayer();
        if (!(level.getBlockEntity(ctx.getClickedPos()) instanceof AnchorBlockEntity be) || player == null) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (player.isShiftKeyDown()) {
            be.disconnectAll();
            be.sync();
            player.displayClientMessage(msg("coupe"), true);
        } else link(level, player, ctx.getItemInHand(), be, type);
        return InteractionResult.CONSUME;
    }

    static void link(Level level, Player player, ItemStack stack, AnchorBlockEntity clicked, TrackType type) {
        CompoundTag tag = stack.getOrCreateTag();
        BlockPos pos = clicked.getBlockPos();
        if (!tag.contains("Sel") || !(level.getBlockEntity(NbtUtils.readBlockPos(tag.getCompound("Sel"))) instanceof AnchorBlockEntity from)
                || from == clicked) {
            tag.put("Sel", NbtUtils.writeBlockPos(pos));
            player.displayClientMessage(msg("depart"), true);
            return;
        }
        tag.remove("Sel");
        AnchorBlockEntity to = clicked;
        // le sens suit les rails déjà posés, pas l'ordre des clics : un support « derrière » arrive, il ne part pas
        AnchorBlockEntity ref = from.linked() ? from : to.linked() ? to : null;
        // d'abord les liaisons : un bout de ligne part, un début de ligne reçoit ; la géométrie ne sert qu'à départager
        int w = wants(from) - wants(to);
        boolean forward = w != 0 ? w > 0 : ref == null || ahead(ref, ref == from ? to : from) == (ref == from);
        if (!forward) { to = from; from = clicked; }
        BlockPos a = from.getBlockPos(), b = to.getBlockPos();
        if (b.equals(from.next) || a.equals(to.next)) { // tronçon déjà posé : on change seulement son type
            AnchorBlockEntity start = b.equals(from.next) ? from : to;
            start.type = type;
            start.sync();
            player.displayClientMessage(msg("relie"), true);
            return;
        }
        if (b.equals(from.nextAlt) || a.equals(to.nextAlt)) { player.displayClientMessage(msg("relie"), true); return; }
        if (from.nextAlt != null || to.prevAlt != null) { player.displayClientMessage(msg("plein"), true); return; }
        if (!a.closerThan(b, MAX_LENGTH)) { player.displayClientMessage(msg("trop_loin"), true); return; }
        // un support qui porte déjà un rail ne bouge jamais : seul un support neuf prend le virage
        boolean freshFrom = !from.linked(), freshTo = !to.linked();
        AnchorBlockEntity fixed = freshFrom == freshTo ? null : freshFrom ? to : from;
        double bend = fixed == null ? 0 : turn(fixed, a, b);
        if (bend > MAX_TURN) {
            player.displayClientMessage(Component.translatable("outil.lapapeterie_parc.virage", (int) Math.round(bend), (int) MAX_TURN), true);
            return;
        }
        boolean branch = from.next != null || to.prev != null;
        boolean mainOut = from.next == null, mainIn = to.prev == null;
        // shortcut: la voie déviée d'un aiguillage partage le type et la couleur de son support de départ
        if (mainOut) { from.next = b; from.type = type; } else from.nextAlt = b;
        if (mainIn) to.prev = a; else to.prevAlt = a;
        if (freshFrom && freshTo) { follow(from, null, a, b); follow(to, null, a, b); }
        else if (freshFrom) follow(from, to, a, b);
        else if (freshTo) follow(to, from, a, b);
        from.sync();
        to.sync();
        player.displayClientMessage(msg(branch ? "aiguillage" : "relie"), true);
    }

    static double chord(BlockPos a, BlockPos b) { return CurveMath.heading(b.getX() - a.getX(), b.getZ() - a.getZ()); }

    static boolean vertical(AnchorBlockEntity fixed, BlockPos a, BlockPos b) {
        return CurveMath.vertical(fixed.yaw, fixed.pitch, b.getX() - a.getX(), b.getY() - a.getY(), b.getZ() - a.getZ());
    }

    /** Pente de la corde a→b vue dans le plan vertical du cap yaw (plus de 90° si elle repart en arrière). */
    static double slope(double yaw, BlockPos a, BlockPos b) {
        return Math.toDegrees(Math.atan2(b.getY() - a.getY(), CurveMath.along(yaw, b.getX() - a.getX(), b.getZ() - a.getZ())));
    }

    /** Angle entre le rail fixe et la corde a→b : au-delà de 80°, l'arc serait trop serré. */
    static double turn(AnchorBlockEntity fixed, BlockPos a, BlockPos b) {
        return Math.abs(vertical(fixed, a, b) ? CurveMath.diff(slope(fixed.yaw, a, b), fixed.pitch) : CurveMath.diff(chord(a, b), fixed.yaw));
    }

    /**
     * Oriente be pour le tronçon a→b : en ligne droite (fixed nul), ou en arc de cercle depuis le cap de fixed.
     * La pente suit celle du tronçon et le dévers n'est jamais touché.
     */
    static void follow(AnchorBlockEntity be, AnchorBlockEntity fixed, BlockPos a, BlockPos b) {
        if (fixed != null && vertical(fixed, a, b)) { // boucle ou montée verticale : arc dans le plan vertical
            be.setOrientation(fixed.yaw, (float) CurveMath.arc(fixed.pitch, slope(fixed.yaw, a, b)), be.roll);
            return;
        }
        double yaw = fixed == null ? chord(a, b) : CurveMath.arc(fixed.yaw, chord(a, b));
        double pitch = Math.toDegrees(Math.atan2(b.getY() - a.getY(), Math.hypot(b.getX() - a.getX(), b.getZ() - a.getZ())));
        be.setOrientation((float) yaw, (float) pitch, be.roll);
    }

    /** +1 : bout de ligne (veut un départ), -1 : début de ligne (veut une arrivée), 0 : indifférent. */
    static int wants(AnchorBlockEntity e) {
        boolean in = e.prev != null || e.prevAlt != null, out = e.next != null || e.nextAlt != null;
        return in == out ? 0 : in ? 1 : -1;
    }

    /** other est-il devant ref, dans le sens de circulation de ref ? */
    static boolean ahead(AnchorBlockEntity ref, AnchorBlockEntity other) {
        return Vec3.atCenterOf(other.getBlockPos()).subtract(Vec3.atCenterOf(ref.getBlockPos())).dot(ref.forward()) >= 0;
    }

    static MutableComponent msg(String k) { return Component.translatable("outil.lapapeterie_parc." + k); }

    @Override public void appendHoverText(ItemStack s, Level l, List<Component> tip, TooltipFlag f) {
        tip.add(msg("aide_rail").withStyle(ChatFormatting.GRAY));
    }
}
