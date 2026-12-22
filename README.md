<div align="center">

# 🎢 La Papeterie — Parc

**Construisez votre parc d'attractions : montagnes russes avec loopings, toboggans aquatiques, wagons personnalisés et décor.**

![Minecraft](https://img.shields.io/badge/Minecraft-1.20.1-62B47A)
![Fabric](https://img.shields.io/badge/Loader-Fabric-DBD0B4)
![Java](https://img.shields.io/badge/Java-17-007396)
![Version](https://img.shields.io/badge/version-1.2.1-6C5CE7)
![Licence](https://img.shields.io/badge/licence-All%20Rights%20Reserved-lightgrey)

</div>

## Installation

1. Minecraft 1.20.1 avec Fabric Loader (0.14 ou plus) et Fabric API.
2. Télécharger `lapapeterie_parc-fabric-1.2.1.jar` dans les [releases](https://github.com/La-Papeterie/LaPapeterie-Parc/releases) et le mettre dans `mods`, **côté client et côté serveur**.

- **Create est facultatif** : il permet seulement d'entraîner les moteurs de chaîne avec ses arbres.
- Il n'y a pas de version Forge.
- Il n'y a **pas encore de recettes** : tout se prend dans l'onglet créatif « La Papeterie - Parc d'attraction » (ou avec `/give`).

## Construire un circuit

1. **Poser des supports** : support de rail, support en béton, ou attache de rail (flottante, pour les loopings). Le rail part dans la direction du regard.
2. **Relier** : avec un rail en main, clic droit sur un support puis sur le suivant (44 blocs max). Refaire l'opération avec un autre rail change le type du tronçon. Accroupi + clic droit : couper.
3. **Régler** : l'outil d'inclinaison ouvre une fenêtre sur le support visé : cap, pente, dévers, courbe auto, looping et sa taille, durée d'arrêt en gare, mode de la chaîne.
4. **Poser le train** : clic droit avec un wagon sur un rail de dépôt, sur son support, ou sur un train à l'arrêt au dépôt. Les suivants s'accrochent à l'arrière (8 wagons max, 4 places chacun). Frapper le train retire le dernier wagon.
5. **Monter** : clic droit sur un wagon, à la place visée. La caméra et le corps des passagers suivent le wagon, loopings compris, en première personne comme en vue extérieure.

Un colorant sur un support change la couleur du rail. Relier un support qui a déjà un rail crée un **aiguillage** : clic droit à main vide pour changer de voie.

| Rail | Effet |
|---|---|
| Parcours | Le train roule à la gravité |
| Station | Arrêt, puis départ automatique après 10 s (réglable de 3 à 120 s) |
| Dépôt | On y pose les wagons ; le train attend le départ |
| Frein | Ralentit ; arrêt complet si le support reçoit de la redstone |
| Monorail d'eau | Remorque les bateaux, même en montée |
| Glissière d'eau | Le bateau glisse ; sans eau, il freine |
| Quai et dépôt d'eau | Comme la station et le dépôt, pour les bateaux |

**Eau** : une glissière coule si une source d'eau, ou un canal rempli au seau, touche l'un de ses supports ou un support plus haut sur le même canal.

**Chaîne** : clic droit avec la chaîne de montée sur un support. Elle tracte le train, ou l'accélère en mode booster. Il faut un **moteur de chaîne** contre un support, alimenté en redstone ou par un arbre Create (sa vitesse suit alors les tr/min).

## Commander les trains

Le **pupitre de départ** agit sur tous les trains à 128 blocs autour : départ, mode automatique ou manuel, rappel au dépôt, arrêt d'urgence. Un signal de redstone sur le support d'une gare ou d'un dépôt fait aussi partir le train. Les barres de sécurité se ferment avant chaque départ : tant qu'elles le sont, on ne peut ni monter ni descendre (sauf d'un wagon sans barrière). Elles s'ouvrent aussi quand un train reste immobile 10 s hors d'une gare.

## Atelier de wagons

Clic droit sur l'atelier pour créer un wagon de tête ou un wagon normal :

- **Coque** : classique, fusée, dragon, chenille, tronc, bateau
- **Sièges** : baquets, banquette, coques hautes
- **Barrières** : arceau lisse, barre en T, aucune
- **Roues** : acier, caoutchouc, jaunes, aucune (bateau)
- **Motif** : aucun, rayures, écailles, flammes, damier
- Trois couleurs et un titre sur les flancs (14 caractères max)

## Décor

Poteau de coaster, canaux d'eau (plat et en pente), barrière de file d'attente, guichet, stands de pop-corn et de barbe à papa, panneau du parc, lampion, ballons (3 couleurs) et dalles (4 couleurs).

## Commandes et configuration

Aucune commande ni fichier de configuration : tout se règle en jeu.

## Compiler depuis les sources

Java 17. Le build a besoin de deux choses qui ne sont pas dans le dépôt :

- le jar `create-fabric-6.0.8.1+build.1744-mc1.20.1.jar`, au chemin indiqué dans `fabric/build.gradle` ;
- dans `fabric/libs/`, trois jars extraits de son dossier `META-INF/jars/` : `base-*` (Porting Lib), `flywheel-fabric-*` et `Ponder-Fabric-*`.

```
./gradlew -p fabric build
```

Le jar sort dans `fabric/build/libs/`.

## État

Depuis la 1.2.0, nouveaux modèles, contrôlés sur des rendus hors jeu. FPS non mesurés.

## Modèles et sons

- Modèles 3D, textures et icônes : `bash tools/blender/tout.sh` (Blender 5.3, environ 20 minutes ; `--vite` pour un brouillon).
- États de blocs, langues, sons, textures planes : `python tools/gen_assets.py`.
- Contrôles sans lancer le jeu : `tools/verif_ressources.py`, `tools/blender/verif.py`, `tools/blender/verif_voie.py`.
- Les sons réutilisent par référence des enregistrements de Minecraft : aucun fichier audio dans le mod.

## Crédits et licence

Auteur : Bready. Tous droits réservés.
