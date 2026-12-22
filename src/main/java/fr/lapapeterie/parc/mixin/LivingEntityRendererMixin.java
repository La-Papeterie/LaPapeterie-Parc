package fr.lapapeterie.parc.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.lapapeterie.parc.client.CoasterCamera;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Les passagers penchent et se retournent avec leur wagon, au lieu de rester droits dans les loopings. */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Inject(method = "setupRotations", at = @At("HEAD"))
    private void parc$tilt(LivingEntity e, PoseStack pose, float age, float bodyYaw, float pt, CallbackInfo ci) { CoasterCamera.tilt(e, pose, pt); }
}
