# Sons du train, synthétisés (aucun fichier externe) : roulement sur rail, chaîne de montée, freins, barres de sécurité.
# Exécuté à la fin de gen_assets.py. Pour utiliser de vrais enregistrements, remplace les .ogg (mono) dans assets/<mod>/sounds/.
import json
import numpy as np
import soundfile as sf

SR = 44100
rng = np.random.default_rng(42)

def band(n, lo, hi, slope=1.0):
    """Bruit filtré passe-bande, périodique (filtre FFT) : se répète sans raccord audible."""
    spec = np.fft.rfft(rng.standard_normal(n))
    f = np.fft.rfftfreq(n, 1 / SR)
    gain = np.clip((f - lo * 0.7) / (lo * 0.3 + 1e-9), 0, 1) * np.clip((hi * 1.3 - f) / (hi * 0.3 + 1e-9), 0, 1)
    out = np.fft.irfft(spec * gain / np.maximum(f, 20) ** (slope - 1 if slope else 0), n)
    return out / (np.abs(out).max() + 1e-9)

def add(buf, i, snd, gain=1.0):
    """Ajoute snd à partir de l'échantillon i, en bouclant (son périodique)."""
    idx = (i + np.arange(len(snd))) % len(buf)
    buf[idx] += snd * gain

def env(n, tau): return np.exp(-np.arange(n) / (tau * SR))
def tone(n, hz): return np.sin(2 * np.pi * hz * np.arange(n) / SR)

def tick(length=0.12, hz_body=110, bright=1.0):
    n = int(length * SR)
    return (band(n, 900, 6500, 0) * env(n, 0.004) * bright + tone(n, hz_body) * env(n, 0.025) * 0.55 + tone(n, 2300) * env(n, 0.010) * 0.12)

def save(name, x, peak=0.85):
    x = x / (np.abs(x).max() + 1e-9) * peak
    sf.write(f'{A}/sounds/{name}.ogg', x.astype(np.float32), SR, format='OGG', subtype='VORBIS')

import os
os.makedirs(f'{A}/sounds', exist_ok=True)

def ring(length, parts):
    """Coup métallique : somme de sinusoïdes amorties (fréquence, durée, poids) + choc grave."""
    n = int(length * SR); t = np.arange(n) / SR
    x = sum(w_ * np.sin(2 * np.pi * f * t) * np.exp(-t / tau) for f, tau, w_ in parts)
    return x + np.sin(2 * np.pi * 85 * t) * np.exp(-t / 0.03) * 0.9 + band(n, 1500, 7000, 0) * np.exp(-t / 0.002) * 0.6

def joint():
    """Joint de rail : choc sourd (bruit grave qui s'éteint vite + coup grave), sans aucune note."""
    n = int(0.12 * SR); t = np.arange(n) / SR
    return band(n, 120, 1800, 1.4) * np.exp(-t / 0.014) + np.sin(2 * np.pi * 62 * t) * np.exp(-t / 0.03) * 0.8

# grondement du roulement (4 s, boucle) : uniquement du bruit filtré en 1/f (aucune note : pas de bourdonnement), plus grave que brillant,
# avec une lente variation d'intensité comme des roues d'acier sur une voie tubulaire
T = 4.0; n = int(T * SR)
slow = 1 + 0.22 * band(n, 0.5, 3, 0)
roll = (band(n, 45, 350, 2.6) * 1.0 + band(n, 350, 2200, 2.0) * 0.45 + band(n, 2200, 7500, 1.2) * 0.06) * slow
save('coaster_roll', roll)

# cliquetis des joints de rail (couche aiguë, 3,2 s) : deux essieux par bogie, espacement et force irréguliers
T = 3.2; n = int(T * SR)
clack = band(n, 1200, 5200, 0) * 0.10 * (1 + 0.5 * band(n, 2, 9, 0))
at = 0.0
for k in range(10):
    at = k * 0.32 + rng.uniform(-0.02, 0.02)
    g = rng.uniform(0.6, 1.0)
    add(clack, int(at * SR), joint(), g)
    add(clack, int((at + 0.055) * SR), joint(), g * 0.7)
save('coaster_clack', clack)

# chaîne : cliquetis d'un cliquet à 8 coups par seconde sur un ronronnement de moteur
T = 2.4; n = int(T * SR); t = np.arange(n) / SR
chain = band(n, 30, 260) * 0.25 + (tone(n, 75) + 0.5 * tone(n, 150) + 0.25 * tone(n, 225)) * 0.06
for k in range(20):
    add(chain, int(k * 0.12 * SR), tick(0.11, 95, 1.2), rng.uniform(0.7, 1.0))
save('coaster_chain', chain)

# freins : sifflement d'air et grincement métallique
T = 2.0; n = int(T * SR); t = np.arange(n) / SR
brake = band(n, 2500, 8000, 0) * (0.55 + 0.25 * np.sin(2 * np.pi * 1 * t / T)) + band(n, 300, 1400) * 0.18
brake += tone(n, 1800) * 0.05 * (1 + 0.5 * np.sin(2 * np.pi * 3 * t / T)) + tone(n, 2650) * 0.025
save('coaster_brake', brake, 0.7)

# barres de sécurité : souffle pneumatique puis claquement du verrou
n = int(1.4 * SR); bars = np.zeros(n)
hiss = band(int(0.55 * SR), 3000, 9500, 0)
bars[:len(hiss)] += hiss * np.minimum(1, np.arange(len(hiss)) / (0.02 * SR)) * np.linspace(1, 0, len(hiss)) ** 1.5 * 0.55
for at, g in ((0.58, 1.0), (0.74, 0.45)):
    m = int(0.25 * SR); i = int(at * SR)
    bars[i:i + m] += (tone(m, 85) * env(m, 0.07) * 0.9 + band(m, 400, 3500, 0) * env(m, 0.02) * 0.8 + tone(m, 1400) * env(m, 0.01) * 0.12) * g
save('coaster_bars', bars)

w(f'{A}/sounds.json', {ev: {'sounds': [f'{M}:{f}'], 'subtitle': f'subtitles.{M}.{ev}'} for ev, f in
                       (('train.roll', 'coaster_roll'), ('train.clack', 'coaster_clack'), ('train.chain', 'coaster_chain'), ('train.brake', 'coaster_brake'), ('train.bars', 'coaster_bars'))})
