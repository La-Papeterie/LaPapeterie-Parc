package fr.lapapeterie.parc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.lapapeterie.parc.Parc;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Maillage lisse (OBJ généré par tools/gen_meshes.py) : faces à 3 ou 4 sommets avec normales lissées et un matériau par face.
 * Il est dessiné avec la texture blanche de l'atlas, teinté par la couleur du matériau.
 */
final class WagonMesh {
    /** Matériaux : body = couleur de la coque, accent = couleur des motifs ; les autres sont fixes (RGB). */
    static final String[] MATS = { "body", "accent", "white", "black", "red", "glass", "wood_cut", "leather", "leather_floor", "metal", "rubber", "yellow", "bark", "wood_ring" };
    static final int[] FIXED = { 0, 0, 0xF2F2F2, 0x1C1C20, 0xC8202E, 0x6A9CC8, 0xE6BE82, 0x30303A, 0x44444E, 0x8C9199, 0x1E1E22, 0xF0C828, 0x7A5632, 0xA97B47 };
    private static final Map<String, WagonMesh> CACHE = new HashMap<>();

    final int count;
    final float[] pos, nor;     // 12 flottants par face (4 sommets ; un triangle répète son dernier sommet)
    final float[] mid;          // centre et composante x de la normale de chaque face : cx, cy, cz, nx
    final int[] mat;

    private WagonMesh(List<float[]> v, List<float[]> n, List<int[]> faces, List<Integer> mats) {
        count = faces.size();
        pos = new float[count * 12]; nor = new float[count * 12]; mid = new float[count * 4]; mat = new int[count];
        for (int f = 0; f < count; f++) {
            int[] idx = faces.get(f);
            float cx = 0, cy = 0, cz = 0, nx = 0;
            for (int k = 0; k < 4; k++) {
                int i = idx[Math.min(k, idx.length - 1)];
                float[] p = v.get(i), q = n.get(i);
                System.arraycopy(p, 0, pos, f * 12 + k * 3, 3);
                System.arraycopy(q, 0, nor, f * 12 + k * 3, 3);
                cx += p[0] / 4; cy += p[1] / 4; cz += p[2] / 4; nx += q[0] / 4;
            }
            mid[f * 4] = cx; mid[f * 4 + 1] = cy; mid[f * 4 + 2] = cz; mid[f * 4 + 3] = nx;
            mat[f] = mats.get(f);
        }
    }

    static WagonMesh get(String name) {
        return CACHE.computeIfAbsent(name, k -> {
            try (var in = Minecraft.getInstance().getResourceManager().open(Parc.id("meshes/" + k + ".obj"));
                 var r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                List<float[]> v = new ArrayList<>(), n = new ArrayList<>();
                List<int[]> faces = new ArrayList<>();
                List<Integer> mats = new ArrayList<>();
                int cur = 0;
                for (String line; (line = r.readLine()) != null; ) {
                    String[] t = line.split(" ");
                    switch (t[0]) {
                        case "v" -> v.add(new float[] { Float.parseFloat(t[1]), Float.parseFloat(t[2]), Float.parseFloat(t[3]) });
                        case "vn" -> n.add(new float[] { Float.parseFloat(t[1]), Float.parseFloat(t[2]), Float.parseFloat(t[3]) });
                        case "usemtl" -> { cur = java.util.Arrays.asList(MATS).indexOf(t[1]); if (cur < 0) cur = 9; }
                        case "f" -> {
                            int[] idx = new int[t.length - 1];
                            for (int i = 1; i < t.length; i++) idx[i - 1] = Integer.parseInt(t[i].split("/")[0]) - 1;
                            faces.add(idx); mats.add(cur);
                        }
                        default -> {}
                    }
                }
                return new WagonMesh(v, n, faces, mats);
            } catch (Exception e) {
                throw new IllegalStateException("maillage illisible : " + k, e);
            }
        });
    }

    /** motif : 0 aucun, 1 rayures, 2 écailles, 3 flammes, 4 damier (appliqués aux flancs de la coque). */
    void draw(PoseStack pose, MultiBufferSource buf, int light, int body, int accent, int motif) {
        VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
        TextureAtlasSprite sp = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(Parc.id("block/blanc"));
        float u = (sp.getU0() + sp.getU1()) / 2, w = (sp.getV0() + sp.getV1()) / 2;
        Matrix4f m = pose.last().pose();
        Matrix3f nm = pose.last().normal();
        for (int f = 0; f < count; f++) {
            int rgb = switch (mat[f]) { case 0 -> body; case 1 -> accent; case 12 -> bark(f); default -> FIXED[mat[f]]; };
            if (mat[f] == 0 && motif > 0 && Math.abs(mid[f * 4 + 3]) > 0.4 && pattern(motif, mid[f * 4 + 1], mid[f * 4 + 2])) rgb = accent;
            int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
            for (int k = 0; k < 4; k++) {
                int i = f * 12 + k * 3;
                vc.vertex(m, pos[i], pos[i + 1], pos[i + 2]).color(r, g, b, 255).uv(u, w).overlayCoords(OverlayTexture.NO_OVERLAY)
                        .uv2(light).normal(nm, nor[i], nor[i + 1], nor[i + 2]).endVertex();
            }
        }
    }

    /** Écorce : brun dont la clarté varie d'un morceau à l'autre (stries le long de la bûche). */
    private int bark(int f) {
        int h = (int) Math.floor(mid[f * 4] * 53) * 73856093 ^ (int) Math.floor(mid[f * 4 + 1] * 53) * 19349663 ^ (int) Math.floor(mid[f * 4 + 2] * 1.6) * 83492791;
        float k = 0.6f + ((h >>> 8) & 255) / 255f * 0.5f;
        return Math.min(255, (int) ((FIXED[12] >> 16 & 255) * k)) << 16 | Math.min(255, (int) ((FIXED[12] >> 8 & 255) * k)) << 8 | Math.min(255, (int) ((FIXED[12] & 255) * k));
    }

    /** Motif sur un flanc : y et z en blocs (y = 0 au niveau du rail, z vers l'avant). */
    static boolean pattern(int motif, float y, float z) {
        switch (motif) {
            case 1: return y > 0.4 && y < 0.52;
            case 2: {
                int row = (int) Math.floor((y - 0.2) / 0.17);
                double cz = (z + 0.95 + (row & 1) * 0.1) / 0.2, fz = cz - Math.floor(cz) - 0.5, fy = ((y - 0.2) / 0.17 - row) - 0.5;
                return row >= 0 && row < 4 && fz * fz * 1.2 + fy * fy < 0.12;
            }
            case 3: {
                double t = z * 2.2, tri = 1 - Math.abs((t - Math.floor(t)) * 2 - 1), h = 0.1 + 0.26 * tri * (0.5 + 0.5 * (0.9 - z) / 1.8);
                return y - 0.28 < h && y > 0.28;
            }
            default: return y > 0.4 && y < 0.7 && ((int) Math.floor(y / 0.1) + (int) Math.floor((z + 1) / 0.1)) % 2 == 0;
        }
    }
}
