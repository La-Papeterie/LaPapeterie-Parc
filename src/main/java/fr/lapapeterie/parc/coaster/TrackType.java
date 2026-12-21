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
    FREIN,
    /** Monorail d'eau : poutre immergée qui remorque les bateaux à vitesse constante, même en montée. */
    EAU,
    /** Glissière : le bateau glisse sur l'eau qui coule depuis une source tout en haut ; à sec, il freine. */
    GLISSE,
    /** Quai d'eau : canal d'embarquement, le bateau s'y arrête comme en gare. */
    STATION_EAU,
    /** Dépôt d'eau : canal où l'on pose et assemble les bateaux. */
    DEPOT_EAU;

    /** Le train y est retenu tant qu'on ne l'a pas fait partir. */
    public boolean holds() { return this == STATION || this == DEPOT || this == STATION_EAU || this == DEPOT_EAU; }

    public boolean isStation() { return this == STATION || this == STATION_EAU; }

    public boolean isDepot() { return this == DEPOT || this == DEPOT_EAU; }

    /** Le train flotte (il s'enfonce dans l'eau et tangue). */
    public boolean water() { return this == EAU || this == GLISSE || this == STATION_EAU || this == DEPOT_EAU; }

    /** Tronçon dessiné comme un canal en béton avec de l'eau dedans. */
    public boolean channel() { return this == GLISSE || this == STATION_EAU || this == DEPOT_EAU; }
}
