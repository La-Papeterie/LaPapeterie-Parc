package fr.lapapeterie.parc.client;

import fr.lapapeterie.parc.Parc;
import fr.lapapeterie.parc.coaster.CoasterTrain;
import fr.lapapeterie.parc.coaster.ControlPanelBlock;
import fr.lapapeterie.parc.coaster.InclineToolItem;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.minecraft.client.Minecraft;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;

public class ParcClient implements ClientModInitializer {
    @Override public void onInitializeClient() {
        BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.cutout(), Parc.BARRIERE, Parc.LAMPION,
                Parc.GUICHET, Parc.STAND_POPCORN, Parc.STAND_BARBE_A_PAPA, Parc.PANNEAU,
                Parc.SUPPORT, Parc.POTEAU, Parc.MOTEUR_CHAINE, Parc.PUPITRE);
        BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.cutout(), Parc.BALLONS);
        InclineToolItem.openScreen = pos -> Minecraft.getInstance().setScreen(new InclineScreen(pos));
        ControlPanelBlock.openScreen = pos -> Minecraft.getInstance().setScreen(new PanelScreen(pos));
        ClientEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof CoasterTrain train) Minecraft.getInstance().getSoundManager().queueTickingSound(new TrainSound(train));
        });
        BlockEntityRenderers.register(Parc.ANCHOR_BE, TrackRenderer::new);
        EntityRendererRegistry.register(Parc.TRAIN_TYPE, TrainRenderer::new);
    }
}
