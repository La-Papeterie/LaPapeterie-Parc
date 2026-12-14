package fr.lapapeterie.parc.coaster;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

/** Compatibilité Create optionnelle : vitesse (tr/min) d'un arbre, engrenage ou rotor Create collé au bloc. */
public final class CreateCompat {
    static final boolean LOADED = FabricLoader.getInstance().isModLoaded("create");

    private CreateCompat() {}

    public static float rpm(Level level, BlockPos pos) { return LOADED ? Kinetic.rpm(level, pos) : 0; }

    /** Classe chargée seulement si Create est présent. */
    private static final class Kinetic {
        static float rpm(Level level, BlockPos pos) {
            float max = 0;
            for (Direction d : Direction.values())
                if (level.getBlockEntity(pos.relative(d)) instanceof com.simibubi.create.content.kinetics.base.KineticBlockEntity k)
                    max = Math.max(max, Math.abs(k.getSpeed()));
            return max;
        }
    }
}
