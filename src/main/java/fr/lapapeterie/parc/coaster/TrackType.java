package fr.lapapeterie.parc.coaster;

/** Type d'un tronçon : choisi par le rail utilisé pour le poser. */
public enum TrackType {
    /** Circuit : le train roule librement. */
    PARCOURS,
    /** Gare : le train s'arrête et attend le pupitre (ou la redstone sur le support). */
    STATION,
    /** Dépôt : on y pose et assemble les wagons ; le train attend le pupitre. */
    DEPOT,
    /** Frein : ralentit le train ; arrêt complet si le support est alimenté. */
    FREIN;

    /** Le train y est retenu tant qu'on ne l'a pas fait partir. */
    public boolean holds() { return this == STATION || this == DEPOT; }
}
