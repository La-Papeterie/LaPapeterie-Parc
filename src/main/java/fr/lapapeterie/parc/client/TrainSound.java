package fr.lapapeterie.parc.client;

import fr.lapapeterie.parc.coaster.CoasterTrain;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** Bruit d'un train (sons de Minecraft) : roulement en roue libre selon la vitesse, cliquetis sur la chaîne. */
public class TrainSound extends AbstractTickableSoundInstance {
    final CoasterTrain train;
    int ticks;

    public TrainSound(CoasterTrain train) {
        super(SoundEvents.MINECART_RIDING, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
        this.train = train;
        looping = true;
        volume = 0;
        x = train.getX(); y = train.getY(); z = train.getZ();
    }

    @Override public void tick() {
        if (train.isRemoved()) { stop(); return; }
        x = train.getX(); y = train.getY(); z = train.getZ();
        float speed = Math.abs(train.speed());
        volume = train.onChain() ? 0 : Math.min(1, speed * 1.5F);
        pitch = 0.7F + speed * 0.4F;
        if (train.onChain() && ticks++ % 4 == 0)
            train.level().playLocalSound(x, y, z, SoundEvents.CHAIN_STEP, SoundSource.NEUTRAL, 1F, 0.6F, false);
    }

    @Override public boolean canStartSilent() { return true; }
}
