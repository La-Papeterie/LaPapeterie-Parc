package fr.lapapeterie.parc.coaster;

/** Géométrie des virages, sans dépendance à Minecraft (vérifiée par tools/CurveCheck.java). Angles en degrés, comme le yaw de Minecraft. */
public final class CurveMath {
    /** Cap du segment qui va dans la direction (dx, dz). */
    public static double heading(double dx, double dz) { return Math.toDegrees(Math.atan2(-dx, dz)); }

    /** Cap à l'autre bout d'un arc de cercle : parti avec le cap fixed, en visant la corde chord. */
    public static double arc(double fixed, double chord) { return 2 * chord - fixed; }

    /** Écart signé entre deux caps, dans [-180, 180). */
    public static double diff(double a, double b) { return ((a - b) % 360 + 540) % 360 - 180; }

    /**
     * Le tronçon de d = (dx, dy, dz) monte-t-il en boucle ou à la verticale, vu d'un support de cap yaw et de pente pitch ?
     * Si oui, l'arc se calcule dans le plan vertical (pente jusqu'à 90° et au-delà), sans changer de cap.
     */
    public static boolean vertical(double yaw, double pitch, double dx, double dy, double dz) {
        double along = along(yaw, dx, dz), side = Math.sqrt(Math.max(0, dx * dx + dz * dz - along * along));
        return side <= Math.hypot(along, dy) && (Math.abs(diff(pitch, 0)) > 40 || Math.abs(dy) >= 0.8 * Math.abs(along) && dy != 0);
    }

    /** Avance horizontale de (dx, dz) dans le sens du cap yaw. */
    public static double along(double yaw, double dx, double dz) {
        return -dx * Math.sin(Math.toRadians(yaw)) + dz * Math.cos(Math.toRadians(yaw));
    }

    /** Longueur des poignées de Bézier (en fraction de la corde) pour suivre un arc qui tourne de turn degrés. */
    public static double handle(double turn) {
        double a = Math.toRadians(Math.min(180, Math.abs(turn)));
        return a < 1e-3 ? 1.0 / 3 : 2.0 / 3 * Math.tan(a / 4) / Math.sin(a / 2);
    }
}
