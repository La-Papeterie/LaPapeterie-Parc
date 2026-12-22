package fr.lapapeterie.parc.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import fr.lapapeterie.parc.Parc;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.MipmapGenerator;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Texture d'une pièce de wagon peinte aux couleurs du plan. La texture cuite est neutre ; le masque dit où est la coque (et ses flancs, pour le motif)
 * et où sont les filets. Peinte une seule fois par combinaison, avec mipmaps et filtrage : ni scintillement, ni gros pixels.
 */
final class WagonTexture extends AbstractTexture {
    // shortcut: 96 textures peintes gardées, à augmenter si un parc montre plus de combinaisons à la fois
    private static final int MAX = 96;
    private static final Map<String, ResourceLocation> CACHE = new LinkedHashMap<>(64, 0.75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, ResourceLocation> e) {
            if (size() <= MAX) return false;
            Minecraft.getInstance().getTextureManager().release(e.getValue());
            return true;
        }
    };
    private static int next;
    private final String piece;
    private final int body, accent, motif;

    private WagonTexture(String piece, int body, int accent, int motif) { this.piece = piece; this.body = body; this.accent = accent; this.motif = motif; }

    static ResourceLocation get(String piece, int body, int accent, int motif) {
        return CACHE.computeIfAbsent(piece + "/" + body + "/" + accent + "/" + motif, k -> {
            ResourceLocation id = Parc.id("wagon_peint/" + next++);
            Minecraft.getInstance().getTextureManager().register(id, new WagonTexture(piece, body, accent, motif));
            return id;
        });
    }

    @Override public void load(ResourceManager rm) throws IOException {
        NativeImage img, mask;
        try (var in = rm.open(Parc.id("textures/wagon/" + piece + ".png"))) { img = NativeImage.read(in); }
        try (var in = rm.open(Parc.id("textures/wagon/" + piece + "_m.png"))) { mask = NativeImage.read(in); }
        try (mask) { paint(img, mask); }
        NativeImage[] mips = MipmapGenerator.generateMipLevels(new NativeImage[] { img }, 4);
        Runnable up = () -> {
            TextureUtil.prepareImage(getId(), 4, img.getWidth(), img.getHeight());
            super.setFilter(true, true);
            for (int i = 0; i < mips.length; i++) mips[i].upload(i, 0, 0, 0, 0, mips[i].getWidth(), mips[i].getHeight(), true, false, true, true);
        };
        if (RenderSystem.isOnRenderThreadOrInit()) up.run(); else RenderSystem.recordRenderCall(up::run);
    }

    /** Le rendu d'entité demande un filtrage « gros pixels » à chaque image : on garde le nôtre. */
    @Override public void setFilter(boolean blur, boolean mipmap) {}

    private void paint(NativeImage img, NativeImage mask) {
        int k = img.getWidth() / mask.getWidth();
        for (int y = 0; y < img.getHeight(); y++)
            for (int x = 0; x < img.getWidth(); x++) {
                int m = mask.getPixelRGBA(x / k, y / k), part = m & 255;
                if (part < 64) continue;
                int tint = accent;
                float mix = part < 160 ? 1 : 0;
                if (part > 160 && part > 224 && motif > 0) mix = pattern(motif, (m >> 8 & 255) / 255F * 1.5F, (m >> 16 & 255) / 255F * 3 - 1.5F);
                int c = img.getPixelRGBA(x, y), out = 0xFF000000;
                for (int s = 0; s < 3; s++) { // NativeImage : octets R, G, B, A
                    int sh = 16 - 8 * s;
                    float t = (body >> sh & 255) * (1 - mix) + (tint >> sh & 255) * mix;
                    out |= Math.min(255, Math.round((c >> 8 * s & 255) * t / 232F)) << 8 * s;   // 232 : clarté de la peinture neutre cuite
                }
                img.setPixelRGBA(x, y, out);
            }
    }

    private static float step(float edge, float v) { return Math.max(0, Math.min(1, (v - edge) / 0.012F + 0.5F)); }

    private static float tri(float t) { return 1 - Math.abs((t - (float) Math.floor(t)) * 2 - 1); }

    /** Part d'accent (0 à 1, bords adoucis) sur un flanc : y = hauteur au-dessus du rail, z = avance, en blocs. */
    static float pattern(int motif, float y, float z) {
        return switch (motif) {
            case 1 -> Math.max(step(0.40F, y) * (1 - step(0.54F, y)), step(0.58F, y) * (1 - step(0.62F, y)));           // deux bandes de course
            case 2 -> {                                                                                                 // écailles : arcs qui se recouvrent
                float h = 0.12F, w = 0.17F, row = (float) Math.floor(y / h), cx = z / w + (row % 2) * 0.5F, dx = (cx - (float) Math.floor(cx) - 0.5F) * w, dy = y - (row + 1) * h;
                float r = (float) Math.sqrt(dx * dx + dy * dy * 0.8F);
                yield step(0.062F, r) * (1 - step(0.086F, r));
            }
            case 3 -> {                                                                                                 // flammes, de l'avant vers l'arrière
                float back = 0.95F - z, lick = tri((y + 0.05F * (float) Math.sin(back * 7)) * 5.2F);
                yield 1 - step(0.25F + 1.25F * lick * lick * (0.55F + 0.45F * tri(y * 2.1F)), back);
            }
            default -> y < 0.36F || y > 0.72F ? 0 : ((int) Math.floor(y / 0.12F) + (int) Math.floor((z + 2) / 0.12F)) % 2;
        };
    }
}
