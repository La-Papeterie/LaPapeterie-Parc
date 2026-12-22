package fr.lapapeterie.parc.mixin;

import fr.lapapeterie.parc.coaster.CoasterTrain;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Barrière fermée : s'accroupir ne fait plus descendre du wagon. Mort, téléportation et déconnexion ne passent pas par ici. */
@Mixin(Player.class)
public abstract class PlayerMixin {
    @Inject(method = "wantsToStopRiding", at = @At("RETURN"), cancellable = true)
    private void parc$bars(CallbackInfoReturnable<Boolean> cir) {
        Player self = (Player) (Object) this;
        if (!cir.getReturnValueZ() || !(self.getVehicle() instanceof CoasterTrain t) || !t.holdsPassenger(self)) return;
        self.displayClientMessage(Component.translatable("entity.lapapeterie_parc.train_coaster.barrieres"), true);
        cir.setReturnValue(false);
    }
}
