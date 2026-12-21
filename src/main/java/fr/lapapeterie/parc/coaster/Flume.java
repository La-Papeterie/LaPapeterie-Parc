package fr.lapapeterie.parc.coaster;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;

import java.util.concurrent.ConcurrentHashMap;

/** Glissière d'eau : elle coule si une source d'eau touche son support le plus haut. */
public final class Flume {
    private static final ConcurrentHashMap<Long, long[]> CACHE = new ConcurrentHashMap<>();

    private Flume() {}

    /** Vrai si la glissière qui part de ce support est alimentée (résultat gardé une demi-seconde, par support et par côté). */
    public static boolean fed(Level level, AnchorBlockEntity a) {
        long key = a.getBlockPos().asLong() * 2 + (level.isClientSide ? 1 : 0), now = level.getGameTime() / 10;
        long[] c = CACHE.get(key);
        if (c != null && c[0] == now) return c[1] == 1;
        boolean v = compute(level, a);
        if (CACHE.size() > 4096) CACHE.clear();
        CACHE.put(key, new long[] { now, v ? 1 : 0 });
        return v;
    }

    /** Source d'eau (ou canal rempli) contre ce support ou contre l'un des supports qui le précèdent sur le même canal : le courant descend jusqu'ici. */
    private static boolean compute(Level level, AnchorBlockEntity a) {
        AnchorBlockEntity cur = a;
        for (int i = 0; i < 256 && cur != null; i++) {
            if (near(level, cur.railBlock())) return true;
            cur = cur.prev != null && level.getBlockEntity(cur.prev) instanceof AnchorBlockEntity p && p.type.channel() ? p : null;
        }
        return false;
    }

    private static boolean near(Level level, BlockPos c) {
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-1, -1, -1), c.offset(1, 1, 1))) {
            var fs = level.getFluidState(p);
            if (fs.isSource() && fs.is(FluidTags.WATER)) return true;
            var st = level.getBlockState(p);
            if (st.getBlock() instanceof CanalBlock && st.getValue(CanalBlock.WATER)) return true; // canal rempli au seau
        }
        return false;
    }
}
