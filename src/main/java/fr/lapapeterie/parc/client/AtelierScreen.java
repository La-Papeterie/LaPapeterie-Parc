package fr.lapapeterie.parc.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import fr.lapapeterie.parc.coaster.AtelierBlock;
import fr.lapapeterie.parc.coaster.WagonDesign;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** Éditeur de wagon : choix des pièces, trois couleurs, titre ; aperçu 3D tournant ; fabrication d'un wagon de tête ou d'un wagon. */
public class AtelierScreen extends Screen {
    static final String[] KEYS = { "Hull", "Seat", "Wheel", "Bar", "Motif" }, IDS = { "hull", "seat", "wheel", "bar", "motif" },
            LABELS = { "coque", "sieges", "roues", "barres", "motif" };
    static final int[] COUNT = { WagonDesign.HULLS, WagonDesign.SEATS, WagonDesign.WHEELS, WagonDesign.BARS, WagonDesign.MOTIFS };
    static final String[] COLOR_KEYS = { "C0", "C1", "C2" };
    /** Dernier plan édité : on reprend où on s'était arrêté. */
    static CompoundTag last = WagonDesign.defaults();

    final BlockPos pos;
    EditBox text;

    public AtelierScreen(BlockPos pos) { super(Component.translatable("atelier.lapapeterie_parc.titre")); this.pos = pos; }

    int left() { return width / 2 - 170; }
    int top() { return height / 2 - 112; }

    @Override protected void init() {
        int x = left(), y = top() + 14;
        for (int r = 0; r < KEYS.length; r++) {
            final int row = r;
            addRenderableWidget(Button.builder(Component.literal("<"), b -> step(row, -1)).bounds(x + 70, y + r * 22, 18, 20).build());
            addRenderableWidget(Button.builder(Component.literal(">"), b -> step(row, 1)).bounds(x + 184, y + r * 22, 18, 20).build());
        }
        text = new EditBox(font, x + 70, y + 5 * 22 + 4 * 24 + 6, 132, 18, Component.translatable("atelier.lapapeterie_parc.texte"));
        text.setMaxLength(WagonDesign.MAX_TEXT);
        text.setValue(last.getString("Text"));
        text.setResponder(s -> last.putString("Text", s));
        addRenderableWidget(text);
        int by = text.getY() + 24;
        addRenderableWidget(Button.builder(Component.translatable("atelier.lapapeterie_parc.tete"), b -> build(true)).bounds(x, by, 166, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("atelier.lapapeterie_parc.wagon"), b -> build(false)).bounds(x + 170, by, 170, 20).build());
    }

    void step(int row, int d) { last.putInt(KEYS[row], Math.floorMod(last.getInt(KEYS[row]) + d, COUNT[row])); }

    void build(boolean head) {
        var buf = PacketByteBufs.create();
        buf.writeBlockPos(pos);
        buf.writeBoolean(head);
        buf.writeNbt(WagonDesign.sanitize(last));
        ClientPlayNetworking.send(AtelierBlock.PACKET, buf);
    }

    int swatchY(int k) { return top() + 14 + 5 * 22 + 12 + k * 24; }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        for (int k = 0; k < 3; k++)
            for (int c = 0; c < 16; c++) {
                int sx = left() + 70 + (c % 8) * 17, sy = swatchY(k) + (c / 8) * 11;
                if (mx >= sx && mx < sx + 15 && my >= sy && my < sy + 9) { last.putInt(COLOR_KEYS[k], WagonDesign.PALETTE[c]); return true; }
            }
        return super.mouseClicked(mx, my, button);
    }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int x = left(), y = top();
        g.fill(x - 8, y - 6, x + 352, y + 238 + 14, 0xC0101014);
        g.drawCenteredString(font, title, width / 2, y, 0xFFFFFF);
        for (int r = 0; r < KEYS.length; r++) {
            int ry = y + 14 + r * 22;
            g.drawString(font, Component.translatable("atelier.lapapeterie_parc." + LABELS[r]), x, ry + 6, 0xA0A0A0);
            Component v = Component.translatable("atelier.lapapeterie_parc." + IDS[r] + "." + last.getInt(KEYS[r]));
            g.drawCenteredString(font, v, x + 136, ry + 6, 0xFFFFFF);
        }
        for (int k = 0; k < 3; k++) {
            int sy = swatchY(k);
            g.drawString(font, Component.translatable("atelier.lapapeterie_parc.c" + k), x, sy + 2, 0xA0A0A0);
            for (int c = 0; c < 16; c++) {
                int sx = x + 70 + (c % 8) * 17, yy = sy + (c / 8) * 11, col = 0xFF000000 | WagonDesign.PALETTE[c];
                boolean on = (last.getInt(COLOR_KEYS[k]) & 0xFFFFFF) == WagonDesign.PALETTE[c];
                g.fill(sx - (on ? 1 : 0), yy - (on ? 1 : 0), sx + 15 + (on ? 1 : 0), yy + 9 + (on ? 1 : 0), on ? 0xFFFFFFFF : 0xFF000000);
                g.fill(sx, yy, sx + 15, yy + 9, col);
            }
        }
        g.drawString(font, Component.translatable("atelier.lapapeterie_parc.texte"), x, text.getY() + 5, 0xA0A0A0);
        super.render(g, mx, my, pt);
        preview(g, x + 272, y + 120, pt);
    }

    /** Aperçu : le wagon (tête, ou wagon si on est en mode corps) tourne lentement. */
    void preview(GuiGraphics g, int cx, int cy, float pt) {
        var level = minecraft.level;
        if (level == null) return;
        var pose = g.pose();
        pose.pushPose();
        pose.translate(cx, cy, 150);
        pose.scale(1, -1, 1);
        pose.scale(78, 78, 78);
        pose.mulPose(Axis.XP.rotationDegrees(-18));
        pose.mulPose(Axis.YP.rotationDegrees(((level.getGameTime() + pt) * 1.5F) % 360 + 35));
        pose.translate(0, -0.55, 0.06);
        Lighting.setupFor3DItems();
        WagonRender.draw(WagonDesign.sanitize(last), true, Mth.clamp(0.5F + 0.5F * Mth.sin((level.getGameTime() + pt) / 25F), 0, 1), pose, g.bufferSource(), 0xF000F0, level, 0, true);
        g.flush();
        pose.popPose();
    }

    @Override public boolean isPauseScreen() { return false; }
}
