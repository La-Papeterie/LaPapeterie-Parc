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
        BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.cutoutMipped(), Parc.BARRIERE, Parc.LAMPION,
                Parc.GUICHET, Parc.STAND_POPCORN, Parc.STAND_BARBE_A_PAPA, Parc.PANNEAU,
                Parc.SUPPORT, Parc.ATTACHE, Parc.POTEAU, Parc.MOTEUR_CHAINE, Parc.PUPITRE);
        BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.cutoutMipped(), Parc.BALLONS);
        BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.cutoutMipped(), Parc.SUPPORT_BETON, Parc.ATELIER);
        BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.translucent(), Parc.CANAL, Parc.CANAL_PENTE);
        net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry.BLOCK.register((s, l, p, t) -> l == null || p == null ? 0x3F76E4 : net.minecraft.client.renderer.BiomeColors.getAverageWaterColor(l, p), Parc.CANAL, Parc.CANAL_PENTE);
        // hitbox des rails : contour du tronçon visé, et clic droit (colorant : colorer ; rail + accroupi : couper)
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_TRANSLUCENT.register(ctx -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null || mc.screen != null) return;
            var hit = fr.lapapeterie.parc.coaster.RailPick.pickFor(mc.player);
            if (hit == null) return;
            var vc = ctx.consumers().getBuffer(RenderType.lines());
            var ps = ctx.matrixStack().last();
            var cam = ctx.camera().getPosition();
            var seg = hit.seg();
            int n = Math.max(2, (int) Math.ceil(seg.length * 2));
            for (double[] lane : new double[][] { { -TrackRenderer.GAUGE, 0 }, { 0, -TrackRenderer.SPINE }, { TrackRenderer.GAUGE, 0 } }) {
                var prev = TrackRenderer.off(seg.at(0), lane[0], lane[1]).subtract(cam);
                for (int i = 1; i <= n; i++) {
                    var cur = TrackRenderer.off(seg.at(seg.length * i / n), lane[0], lane[1]).subtract(cam);
                    var d = cur.subtract(prev).normalize();
                    vc.vertex(ps.pose(), (float) prev.x, (float) prev.y, (float) prev.z).color(255, 255, 255, 230).normal(ps.normal(), (float) d.x, (float) d.y, (float) d.z).endVertex();
                    vc.vertex(ps.pose(), (float) cur.x, (float) cur.y, (float) cur.z).color(255, 255, 255, 230).normal(ps.normal(), (float) d.x, (float) d.y, (float) d.z).endVertex();
                    prev = cur;
                }
            }
        });
        net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player, level, hand) -> {
            var stack = player.getItemInHand(hand);
            boolean dye = stack.getItem() instanceof net.minecraft.world.item.DyeItem, cut = stack.getItem() instanceof fr.lapapeterie.parc.coaster.RailItem && player.isShiftKeyDown();
            boolean wagon = stack.getItem() instanceof fr.lapapeterie.parc.coaster.WagonItem;
            if (!level.isClientSide || (!dye && !cut && !wagon) || fr.lapapeterie.parc.coaster.RailPick.pickFor(player) == null)
                return net.minecraft.world.InteractionResultHolder.pass(stack);
            var buf = net.fabricmc.fabric.api.networking.v1.PacketByteBufs.create();
            buf.writeByte(dye ? 0 : wagon ? 2 : 1);
            net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(fr.lapapeterie.parc.coaster.RailInteract.PACKET, buf);
            player.swing(hand);
            return net.minecraft.world.InteractionResultHolder.success(stack);
        });
        InclineToolItem.openScreen = pos -> Minecraft.getInstance().setScreen(new InclineScreen(pos));
        ControlPanelBlock.openScreen = pos -> Minecraft.getInstance().setScreen(new PanelScreen(pos));
        fr.lapapeterie.parc.coaster.AtelierBlock.openScreen = pos -> Minecraft.getInstance().setScreen(new AtelierScreen(pos));
        MeshModels.register();
        for (var item : new net.minecraft.world.level.ItemLike[] { Parc.WAGON, Parc.WAGON_TETE, Parc.WAGON_PERSO, Parc.WAGON_PERSO_TETE })
            net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry.INSTANCE.register(item, WagonRender::item);
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_SETUP.register(ctx -> TrackRenderer.frustum = ctx.frustum());
        ClientEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof CoasterTrain train) for (TrainSound.Kind k : TrainSound.Kind.values())
                    Minecraft.getInstance().getSoundManager().queueTickingSound(new TrainSound(train, k));
        });
        // distance entre le support choisi et celui visé, pendant qu'on tient un rail
        net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register((g, dt) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null || mc.screen != null) return;
            for (var hand : net.minecraft.world.InteractionHand.values()) {
                var stack = mc.player.getItemInHand(hand);
                if (!(stack.getItem() instanceof fr.lapapeterie.parc.coaster.RailItem) || stack.getTag() == null || !stack.getTag().contains("Sel")) continue;
                net.minecraft.core.BlockPos from = net.minecraft.nbt.NbtUtils.readBlockPos(stack.getTag().getCompound("Sel"));
                net.minecraft.world.phys.Vec3 target = mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult h && h.getType() != net.minecraft.world.phys.HitResult.Type.MISS
                        ? net.minecraft.world.phys.Vec3.atCenterOf(h.getBlockPos()) : mc.player.position();
                double d = target.distanceTo(net.minecraft.world.phys.Vec3.atCenterOf(from));
                int max = fr.lapapeterie.parc.coaster.RailItem.MAX_LENGTH;
                var text = net.minecraft.network.chat.Component.translatable("hud.lapapeterie_parc.distance", String.format("%.1f", d), max);
                int w = mc.font.width(text), x = (g.guiWidth() - w) / 2, y = g.guiHeight() / 2 + 18;
                g.drawString(mc.font, text, x, y, d <= max ? 0x55FF55 : 0xFF5555);
                return;
            }
        });
        BlockEntityRenderers.register(Parc.ANCHOR_BE, TrackRenderer::new);
        EntityRendererRegistry.register(Parc.TRAIN_TYPE, TrainRenderer::new);
    }
}
