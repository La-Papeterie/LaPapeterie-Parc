import fr.lapapeterie.parc.coaster.CurveMath;

/** javac -d build/check ../src/main/java/fr/lapapeterie/parc/coaster/CurveMath.java CurveCheck.java && java -ea -cp build/check CurveCheck */
public class CurveCheck {
    public static void main(String[] args) {
        double south = CurveMath.heading(0, 1), west = CurveMath.heading(-1, 0);
        assert Math.abs(CurveMath.arc(south, south) - south) < 1e-9 : "une ligne droite doit rester droite";
        assert Math.abs(CurveMath.diff(CurveMath.arc(south, CurveMath.heading(-1, 1)), west)) < 1e-9 : "virage de 90 degrés";
        assert Math.abs(CurveMath.diff(-170, 170) - 20) < 1e-9;
        assert Math.abs(CurveMath.handle(0) - 1.0 / 3) < 1e-9 && Math.abs(CurveMath.handle(90) - 0.3905) < 1e-3;
        // looping de rayon 5 posé avec un support tous les quarts de tour : 0 -> 90 -> 180 -> 270 -> 360
        double[][] chords = { { 5, 5 }, { -5, 5 }, { -5, -5 }, { 5, -5 } };
        double pitch = 0;
        for (int i = 0; i < 4; i++) {
            double dz = chords[i][0], dy = chords[i][1];
            assert CurveMath.vertical(south, pitch, 0, dy, dz) : "quart " + i;
            pitch = CurveMath.arc(pitch, Math.toDegrees(Math.atan2(dy, CurveMath.along(south, 0, dz))));
            assert Math.abs(CurveMath.diff(pitch, 90 * (i + 1))) < 1e-9 : "pente " + pitch;
        }
        assert !CurveMath.vertical(south, 0, 0, 1, 6) && !CurveMath.vertical(south, 0, -5, 0, 5) : "pente douce et virage à plat";
        System.out.println("CurveCheck OK");
    }
}
