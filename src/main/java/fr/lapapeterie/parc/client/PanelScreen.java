package fr.lapapeterie.parc.client;

import fr.lapapeterie.parc.coaster.CoasterTrain;
import fr.lapapeterie.parc.coaster.ControlPanelBlock;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;

import java.util.List;

/** Fenêtre du pupitre : départ, mode automatique ou manuel, arrêt d'urgence. */
public class PanelScreen extends Screen {
    static final String[] BUTTONS = { "depart", "mode", "urgence", "rappel" };
    final BlockPos pos;

    public PanelScreen(BlockPos pos) {
        super(Component.translatable("block.lapapeterie_parc.pupitre"));
        this.pos = pos;
    }

    @Override protected void init() {
        for (int i = 0; i < BUTTONS.length; i++) {
            final int action = i;
            addRenderableWidget(Button.builder(Component.translatable("block.lapapeterie_parc.pupitre.bouton_" + BUTTONS[i]), b -> {
                var buf = PacketByteBufs.create();
                buf.writeBlockPos(pos);
                buf.writeByte(action);
                ClientPlayNetworking.send(ControlPanelBlock.PACKET, buf);
            }).bounds(width / 2 - 100, height / 2 - 36 + i * 24, 200, 20).build());
        }
    }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        g.drawCenteredString(font, title, width / 2, height / 2 - 70, 0xFFFFFF);
        List<CoasterTrain> trains = minecraft.level.getEntitiesOfClass(CoasterTrain.class, new AABB(pos).inflate(ControlPanelBlock.RANGE));
        Component state = trains.isEmpty() ? Component.translatable("block.lapapeterie_parc.pupitre.sans_train")
                : Component.translatable("block.lapapeterie_parc.pupitre.etat", trains.size(),
                Component.translatable("block.lapapeterie_parc.pupitre." + (trains.stream().anyMatch(CoasterTrain::manual) ? "manuel" : "auto")),
                Component.translatable("block.lapapeterie_parc.pupitre." + (trains.stream().anyMatch(CoasterTrain::stopped) ? "bloque" : "libre")));
        g.drawCenteredString(font, state, width / 2, height / 2 - 52, 0xFFD050);
        super.render(g, mx, my, pt);
    }

    @Override public boolean isPauseScreen() { return false; }
}
