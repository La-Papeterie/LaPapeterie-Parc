package fr.lapapeterie.parc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.lapapeterie.parc.Parc;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Dessine un wagon personnalisé : pièces (châssis, roues, coque, sièges, motif), barrières animées et titre sur les flancs. */
public final class WagonRender {
    /** Charnières des barres, au-dessus des dossiers : (x, z) en pixels du modèle, à 28,5 px de hauteur. */
    static final double[][] HINGES = { { 4, 8 }, { 12, 8 }, { 4, -3.2 }, { 12, -3.2 } };
    private static final Map<String, List<ItemStack>> CACHE = new HashMap<>();
    private static final ItemStack BAR_ARC = new ItemStack(Parc.WAGON_BARRE);

    private WagonRender() {}

    private static ItemStack piece(int model, CompoundTag d) {
        ItemStack s = new ItemStack(Parc.WAGON_PIECE);
        CompoundTag t = s.getOrCreateTag();
        t.putInt("CustomModelData", model);
        t.putInt("C0", d.getInt("C0"));
        t.putInt("C1", d.getInt("C1"));
        return s;
    }

    private static List<ItemStack> pieces(CompoundTag d, boolean head) {
        String key = head + d.toString();
        List<ItemStack> list = CACHE.get(key);
        if (list != null) return list;
        if (CACHE.size() > 200) CACHE.clear();
        list = new ArrayList<>();
        list.add(piece(600, d));
        list.add(piece(300 + d.getInt("Wheel"), d));
        list.add(piece((head ? 150 : 100) + d.getInt("Hull"), d));
        list.add(piece(200 + d.getInt("Seat"), d));
        if (d.getInt("Motif") > 0) list.add(piece(500 + d.getInt("Motif"), d));
        CACHE.put(key, list);
        return list;
    }

    /** closed : 0 = barrières levées, 1 = baissées. */
    public static void draw(CompoundTag d, boolean head, float closed, PoseStack pose, MultiBufferSource buf, int light, Level level, int seed, boolean near) {
        var items = Minecraft.getInstance().getItemRenderer();
        int body = d.getInt("C0"), accent = d.getInt("C1");
        if (near) { // de loin on ne dessine que la coque
            if (d.getInt("Wheel") < 3) { // roues « aucune » : bateau, pas de châssis
                WagonMesh.get("chassis").draw(pose, buf, light, body, accent, 0);
                WagonMesh.get("wheel_" + d.getInt("Wheel")).draw(pose, buf, light, body, accent, 0);
            }
            WagonMesh.get("seat_" + d.getInt("Seat")).draw(pose, buf, light, body, accent, 0);
        }
        WagonMesh.get("hull_" + d.getInt("Hull") + (head ? "_head" : "_car")).draw(pose, buf, light, body, accent, d.getInt("Motif"));
        int bar = d.getInt("Bar");
        if (bar < 2 && near) {
            ItemStack stack = bar == 0 ? BAR_ARC : barT();
            for (double[] h : HINGES) {
                pose.pushPose();
                pose.translate((h[0] - 8) / 16, (28.5 - 8) / 16, (h[1] - 8) / 16);
                pose.mulPose(Axis.XP.rotationDegrees(-100 * (1 - closed)));
                items.renderStatic(stack, ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, pose, buf, level, seed);
                pose.popPose();
            }
        }
        String text = d.getString("Text");
        if (!text.isEmpty() && near) {
            Font font = Minecraft.getInstance().font;
            float width = Math.max(1, font.width(text)), s = Math.min(0.03125F, 1.25F / width);
            int color = 0xFF000000 | d.getInt("C2");
            for (int side = -1; side <= 1; side += 2) {
                pose.pushPose();
                pose.translate((side < 0 ? -2.95 - 8 : 18.95 - 8) / 16, (17.5 - 8) / 16, (7 - 8) / 16);
                pose.mulPose(Axis.YP.rotationDegrees(side < 0 ? -90 : 90));
                pose.scale(s, -s, s);
                font.drawInBatch(text, -width / 2F, -4F, color, false, pose.last().pose(), buf, Font.DisplayMode.NORMAL, 0, light);
                pose.popPose();
            }
        }
    }

    private static ItemStack barTCache;
    private static ItemStack barT() {
        if (barTCache == null) { barTCache = new ItemStack(Parc.WAGON_PIECE); barTCache.getOrCreateTag().putInt("CustomModelData", 401); }
        return barTCache;
    }
}
