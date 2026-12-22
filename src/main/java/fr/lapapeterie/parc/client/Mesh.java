package fr.lapapeterie.parc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.lapapeterie.parc.Parc;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Maillage fait dans Blender (tools/blender) : 4 sommets par quad, 8 flottants par sommet (x y z u v nx ny nz), en blocs. */
public final class Mesh {
    static final int STRIDE = 8;
    private static final Map<String, Mesh> CACHE = new ConcurrentHashMap<>();
    final float[] v;

    Mesh(float[] v) { this.v = v; }

    static void clear() { CACHE.clear(); }

    static Mesh get(String name) {
        return CACHE.computeIfAbsent(name, n -> {
            try (var in = new DataInputStream(new BufferedInputStream(Minecraft.getInstance().getResourceManager().open(Parc.id("meshes/" + n + ".mesh"))))) {
                float[] v = new float[in.readInt() * 4 * STRIDE];
                for (int i = 0; i < v.length; i++) v[i] = in.readFloat();
                return new Mesh(v);
            } catch (IOException e) {
                throw new UncheckedIOException("maillage illisible : " + n, e);
            }
        });
    }

    /** Dessine avec la texture propre au maillage (uv de 0 à 1). */
    void draw(PoseStack.Pose pose, VertexConsumer vc, int light) { emit(vc, pose, v, v.length, null, null, light); }

    /**
     * Envoie des sommets déjà calculés. C'est la boucle la plus chaude du mod : matrices dépliées, aucun objet créé.
     * rgb et lights : une valeur par quad, ou null (blanc, ou lumière unique).
     */
    static void emit(VertexConsumer vc, PoseStack.Pose pose, float[] v, int len, int[] rgb, int[] lights, int light) {
        Matrix4f m = pose.pose();
        var n = pose.normal();
        float a = m.m00(), b = m.m10(), c = m.m20(), d = m.m30(), e = m.m01(), f = m.m11(), g = m.m21(), h = m.m31(), i = m.m02(), j = m.m12(), k = m.m22(), l = m.m32();
        float na = n.m00, nb = n.m10, nc = n.m20, nd = n.m01, ne = n.m11, nf = n.m21, ng = n.m02, nh = n.m12, ni = n.m22;
        float r = 1, gr = 1, bl = 1;
        for (int p = 0; p < len; p += STRIDE) {
            if ((p & 31) == 0) {
                if (rgb != null) { int q = rgb[p >> 5]; r = (q >> 16 & 255) / 255F; gr = (q >> 8 & 255) / 255F; bl = (q & 255) / 255F; }
                if (lights != null) light = lights[p >> 5];
            }
            float x = v[p], y = v[p + 1], z = v[p + 2], nx = v[p + 5], ny = v[p + 6], nz = v[p + 7];
            vc.vertex(a * x + b * y + c * z + d, e * x + f * y + g * z + h, i * x + j * y + k * z + l, r, gr, bl, 1F, v[p + 3], v[p + 4], OverlayTexture.NO_OVERLAY, light,
                    na * nx + nb * ny + nc * nz, nd * nx + ne * ny + nf * nz, ng * nx + nh * ny + ni * nz);
        }
    }

    /** Quads ordinaires du jeu, tournés autour du centre du bloc : marchent avec tous les moteurs de rendu. L'éclairage est déjà cuit dans la texture. */
    List<BakedQuad> bake(TextureAtlasSprite sprite, Matrix4f turn) {
        List<BakedQuad> out = new ArrayList<>(v.length / 32);
        Vector3f p = new Vector3f(), sum = new Vector3f();
        for (int q = 0; q < v.length; q += 32) {
            int[] data = new int[32];
            sum.zero();
            for (int i = 0; i < 4; i++) {
                int a = q + i * STRIDE, b = i * 8;
                turn.transformPosition(p.set(v[a] - 0.5F, v[a + 1] - 0.5F, v[a + 2] - 0.5F));
                data[b] = Float.floatToRawIntBits(p.x + 0.5F);
                data[b + 1] = Float.floatToRawIntBits(p.y + 0.5F);
                data[b + 2] = Float.floatToRawIntBits(p.z + 0.5F);
                data[b + 3] = -1;
                data[b + 4] = Float.floatToRawIntBits(sprite.getU(v[a + 3] * 16));
                data[b + 5] = Float.floatToRawIntBits(sprite.getV(v[a + 4] * 16));
                turn.transformDirection(p.set(v[a + 5], v[a + 6], v[a + 7])).normalize();
                data[b + 7] = (byte) (p.x * 127) & 255 | ((byte) (p.y * 127) & 255) << 8 | ((byte) (p.z * 127) & 255) << 16;
                sum.add(p);
            }
            out.add(new BakedQuad(data, -1, Direction.getNearest(sum.x, sum.y, sum.z), sprite, false));
        }
        return out;
    }
}
