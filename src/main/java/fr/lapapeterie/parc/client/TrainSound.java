package fr.lapapeterie.parc.client;

import fr.lapapeterie.parc.Parc;
import fr.lapapeterie.parc.coaster.CoasterTrain;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/** Sons en boucle d'un train (un par situation) : roulement, chaîne de montée, freins. Le volume suit l'état du train. */
public class TrainSound extends AbstractTickableSoundInstance {
    public enum Kind {
        ROLL(Parc.SND_ROLL), CLACK(Parc.SND_CLACK), CHAIN(Parc.SND_CHAIN), BRAKE(Parc.SND_BRAKE);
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
        x = train.getX(); y = train.getY(); z = train.getZ();
        float speed = Math.abs(train.speed()), target;
        switch (kind) {
            case ROLL -> { target = speed < 0.02F ? 0 : Math.min(1, 0.3F + speed * 0.9F) * (train.onChain() ? 0.4F : 1); pitch = 0.8F + speed * 0.35F; }
            case CLACK -> { target = train.onChain() || speed < 0.05F ? 0 : Math.min(1, speed * 1.3F); pitch = 0.8F + speed * 0.4F; }
            case CHAIN -> { target = train.onChain() ? 1 : 0; pitch = 0.8F + speed * 0.6F; }
            default -> { target = train.braking() && speed > 0.02F ? Math.min(1, 0.3F + speed * 2) : 0; pitch = 0.8F + speed * 0.5F; }
        }
        volume += (target - volume) * 0.3F; // fondu : pas de claquement quand le son démarre ou s'arrête
    }

    @Override public boolean canStartSilent() { return true; }
}
