package fr.lapapeterie.parc.coaster;

import net.minecraft.nbt.CompoundTag;

/** Plan d'un wagon personnalisé (NBT) : styles de coque, sièges, roues, barrières, motif, trois couleurs et un titre. */
public final class WagonDesign {
    public static final int HULLS = 6, SEATS = 3, WHEELS = 4, BARS = 3, MOTIFS = 5, MAX_TEXT = 14;
    /** Les 16 couleurs de teinture de Minecraft. */
    public static final int[] PALETTE = { 0xF9FFFE, 0xF9801D, 0xC74EBD, 0x3AB3DA, 0xFED83D, 0x80C71F, 0xF38BAA, 0x474F52,
            0x9D9D97, 0x169C9C, 0x8932B8, 0x3C44AA, 0x835432, 0x5E7C16, 0xB02E26, 0x1D1D21 };

    /** Plan des wagons d'origine : à lire seulement, ne jamais modifier. */
    public static final CompoundTag DEFAUT = defaults();

    private WagonDesign() {}

    public static CompoundTag defaults() {
        CompoundTag t = new CompoundTag();
        t.putInt("C0", 0xB02E26); t.putInt("C1", 0xFED83D); t.putInt("C2", 0xF9FFFE);
        return sanitize(t);
    }

    private static int clamp(int v, int max) { return Math.max(0, Math.min(max - 1, v)); }

    /** Copie nettoyée : valeurs bornées, titre limité (une entrée du client n'est jamais crue telle quelle). */
    public static CompoundTag sanitize(CompoundTag in) {
        CompoundTag t = new CompoundTag();
        t.putInt("Hull", clamp(in.getInt("Hull"), HULLS));
        t.putInt("Seat", clamp(in.getInt("Seat"), SEATS));
        t.putInt("Wheel", clamp(in.getInt("Wheel"), WHEELS));
        t.putInt("Bar", clamp(in.getInt("Bar"), BARS));
        t.putInt("Motif", clamp(in.getInt("Motif"), MOTIFS));
        for (String k : new String[] { "C0", "C1", "C2" }) t.putInt(k, in.getInt(k) & 0xFFFFFF);
        String text = in.getString("Text").replaceAll("[\\p{Cntrl}§]", "");
        t.putString("Text", text.length() > MAX_TEXT ? text.substring(0, MAX_TEXT) : text);
        return t;
    }
}
