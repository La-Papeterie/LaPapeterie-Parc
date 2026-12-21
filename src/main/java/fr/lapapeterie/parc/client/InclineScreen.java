package fr.lapapeterie.parc.client;

import fr.lapapeterie.parc.coaster.AnchorBlockEntity;
import fr.lapapeterie.parc.coaster.InclineToolItem;
import fr.lapapeterie.parc.coaster.TrackType;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Fenêtre de l'outil d'inclinaison : cap, pente et dévers d'un support. Le rail bouge en direct derrière. */
public class InclineScreen extends Screen {
    static final String[] ROWS = { "cap", "pente", "devers" };
    static final int[] STEPS = { -15, -5, 5, 15 };
    final BlockPos pos;

    public InclineScreen(BlockPos pos) {
        super(Component.translatable("item.lapapeterie_parc.outil_inclinaison"));
        this.pos = pos;
    }

    int left() { return width / 2 - 130; }
    int top() { return height - 202; } // en bas de l'écran pour laisser voir le rail

    @Override protected void init() {
        for (int row = 0; row < ROWS.length; row++) {
            final int axis = row;
            int y = top() + 18 + row * 24;
            for (int i = 0; i < STEPS.length; i++) {
                final int step = STEPS[i];
                add(left() + 100 + i * 32, y, 30, Component.literal((step > 0 ? "+" : "") + step), axis, step);
            }
            if (row > 0) add(left() + 228, y, 30, Component.literal("0"), axis, 0);
        }
        if (minecraft.level.getBlockEntity(pos) instanceof AnchorBlockEntity be && be.type.isStation())
            for (int i = 0; i < STEPS.length; i++) {
                int step = Math.abs(STEPS[i]) == 15 ? STEPS[i] : STEPS[i] / 5; // -15, -1, +1, +15 secondes
                add(left() + 100 + i * 32, top() + 90, 30, Component.literal((step > 0 ? "+" : "") + step), InclineToolItem.WAIT, step);
            }
        if (minecraft.level.getBlockEntity(pos) instanceof AnchorBlockEntity be && be.loopOwner() != null) {
            addRenderableWidget(Button.builder(Component.translatable("outil.lapapeterie_parc.looping"), b -> send(InclineToolItem.LOOP, 0))
                    .bounds(left(), top() + 138, 150, 20).build());
            add(left() + 156, top() + 138, 30, Component.literal("-1"), InclineToolItem.LOOP_SIZE, -1);
            add(left() + 188, top() + 138, 30, Component.literal("+1"), InclineToolItem.LOOP_SIZE, 1);
        }
        if (minecraft.level.getBlockEntity(pos) instanceof AnchorBlockEntity ch && ch.chain)
            add(left(), top() + 162, 260, Component.translatable("outil.lapapeterie_parc.chaine_mode", Component.translatable("outil.lapapeterie_parc.chaine_" + (ch.boost ? "booster" : "montee"))), InclineToolItem.BOOST, 0);
        add(left(), top() + 114, 260, Component.translatable("outil.lapapeterie_parc.courbe_auto"), InclineToolItem.AUTO, 0);
    }

    void add(int x, int y, int w, Component label, int action, int step) {
        addRenderableWidget(Button.builder(label, b -> send(action, step)).bounds(x, y, w, 20).build());
    }

    void send(int action, int step) {
        var buf = PacketByteBufs.create();
        buf.writeBlockPos(pos);
        buf.writeByte(action);
        buf.writeByte(step);
        ClientPlayNetworking.send(InclineToolItem.PACKET, buf);
    }


    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        if (!(minecraft.level.getBlockEntity(pos) instanceof AnchorBlockEntity be)) { onClose(); return; }
        g.fill(left() - 8, top() - 6, left() + 268, top() + 192, 0xC0101014);
        g.drawCenteredString(font, title, width / 2, top(), 0xFFFFFF);
        float[] values = { be.yaw, be.pitch, be.roll };
        for (int row = 0; row < ROWS.length; row++)
            g.drawString(font, Component.translatable("outil.lapapeterie_parc." + ROWS[row]).append(" : " + Math.round(values[row]) + "°"),
                    left(), top() + 24 + row * 24, 0xFFFFFF);
        if (be.type.isStation())
            g.drawString(font, Component.translatable("outil.lapapeterie_parc.arret", be.wait), left(), top() + 96, 0xFFFFFF);
        var lo = be.loopOwner();
        if (lo != null)
            g.drawString(font, Component.translatable(lo.loop ? "outil.lapapeterie_parc.loop_oui" : "outil.lapapeterie_parc.loop_non",
                    lo.loopSize == 0 ? Component.translatable("outil.lapapeterie_parc.auto") : Component.literal("" + lo.loopSize)),
                    left() + 222, top() + 144, 0xFFFFFF);
        super.render(g, mx, my, pt);
    }

    @Override public boolean isPauseScreen() { return false; }
}
