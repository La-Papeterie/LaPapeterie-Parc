package fr.lapapeterie.parc.client;

import fr.lapapeterie.parc.Parc;
import fr.lapapeterie.parc.coaster.CoasterTrain;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/** Sons en boucle d'un train : roulement, vent (pour les passagers), eau. Les bruits brefs (chaîne, joints, freins) partent de CoasterTrain.noises. */
public class TrainSound extends AbstractTickableSoundInstance {
    public enum Kind {
        ROLL(Parc.SND_ROLL), WIND(Parc.SND_WIND), WATER(Parc.SND_WATER);
        final SoundEvent event;
        Kind(SoundEvent event) { this.event = event; }
    }

    final CoasterTrain train;
    final Kind kind;

    public TrainSound(CoasterTrain train, Kind kind) {
        super(kind.event, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
        this.train = train;
        this.kind = kind;
        looping = true;
        volume = 0;
        x = train.getX(); y = train.getY(); z = train.getZ();
    }

    @Override public void tick() {
        if (train.isRemoved()) { stop(); return; }
        // au wagon le plus proche : un long train passe devant le joueur, il ne « saute » pas de la tête à la queue
        var p = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double best = Double.MAX_VALUE;
        if (train.frames != null) for (var f : train.frames) if (f != null && f.pos().distanceToSqr(p) < best) { best = f.pos().distanceToSqr(p); x = f.pos().x; y = f.pos().y; z = f.pos().z; }
        float speed = Math.abs(train.speed()), target;
        boolean wet = train.wet != null && train.wet.length > 0 && train.wet[0];
        switch (kind) {
            case ROLL -> { target = wet || speed < 0.02F ? 0 : Math.min(1, 0.15F + speed * 0.75F) * (train.onChain() ? 0.5F : 1); pitch = 0.7F + Math.min(0.9F, speed * 0.45F); }
            case WIND -> {
                boolean aboard = Minecraft.getInstance().player != null && Minecraft.getInstance().player.getVehicle() == train;
                target = aboard ? Math.min(1, speed * speed * 0.6F) : 0; pitch = 0.8F + Math.min(0.6F, speed * 0.3F);
            }
            default -> { target = wet && speed > 0.03F ? Math.min(1, 0.25F + speed) : 0; pitch = 0.8F + Math.min(0.6F, speed * 0.4F); }
        }
        volume += (target - volume) * 0.25F; // fondu : pas de claquement quand le son démarre ou s'arrête
    }

    @Override public boolean canStartSilent() { return true; }
}
