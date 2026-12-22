# Journal des modifications - LaPapeterie-Parc-main

Entrées les plus récentes en haut. Voir `CLAUDE.md` : lire après chaque pull, compléter après chaque push.

## 22/12/2026 - 1.2.1 - Bready (Claude) : barrières verrouillées, caméra réparée

- Barrières fermées, même en partie : on ne monte plus et sneak ne fait plus descendre (`PlayerMixin`). Un wagon aux barrières « Aucune » reste libre. Elles s'ouvrent après 10 s d'immobilité (panne, arrêt d'urgence) ou si le rail est coupé.
- Caméra : `diegesis` refaisait l'orientation après Parc et perdait le roulis ; Parc remet la sienne juste avant le rendu (`CoasterCamera.Hold`). Il manquait aussi un demi-tour dans la matrice de vue. La vue extérieure suit le wagon.
- Les passagers penchent avec le wagon (`LivingEntityRendererMixin`).
- Non vérifié en jeu par Claude.
- Point d'attention : en wagon, Parc impose sa caméra aux autres mods (cinématique AFK, FaceTime).

## 22/12/2026 - 1.2.0 - Bready (Claude) : wagons réparés, modèles, textures et sons refaits

- Pose des wagons : l'entité naissait en 0,0,0 et se perdait dès que le dépôt était loin de là. Bug reproduit avec la 1.1.0, corrigé et vérifié sur un serveur de test. On peut aussi poser un wagon sur le rail visé ou sur un train arrêté au dépôt.
- Tous les modèles, textures et icônes refaits dans Blender (`tools/blender/`), chargés par `client/Mesh`, `MeshModels` et `WagonTexture`. Piliers avec brides (`bas`, `haut`), rails ronds, chaîne à maillons.
- Sons synthétisés supprimés, remplacés par des enregistrements de Minecraft cités dans `sounds.json`.
- Optimisation : géométrie des rails gardée en mémoire, cache des tronçons séparé client / serveur, rien de dessiné hors champ, wagons simplifiés de loin.
- Non vérifié par Claude : le nouveau rendu en jeu, les FPS, le pack complet.
- Points d'attention : le jar passe de 0,7 à 18 Mo. Les objets internes `wagon_piece`, `wagon_barre` et `chaine_roue` n'existent plus. Un wagon perdu par la 1.1.0 peut réapparaître à son dépôt si quelqu'un passe près de 0,0. Anciens scripts et modèles Blockbench retirés du dépôt.

## 21/12/2026 - 1.1.0 - Yahiito (Claude) : documentation

- Ajout de README.md, CLAUDE.md et JOURNAL.md. Aucun changement de code ni de version.
- La 1.1.0 compile une fois `fabric/libs/` rempli (dossier ignoré par git) : y extraire du jar Create `base-*`, `flywheel-fabric-*` et `Ponder-Fabric-*` (dans `META-INF/jars/`). Sans eux, erreur sur `CreateCompat.java`.
- Non testé en jeu : le README est écrit d'après le code.
- Points d'attention : aucune recette, les objets ne s'obtiennent qu'en créatif ou avec `/give`.

## 21/12/2026 - 1.1.0 - Bready : atelier, eau et loopings

- Atelier de wagons, bateaux, loopings, caméra qui suit le wagon, barres de sécurité, booster, rappel au dépôt, sons, piliers en treillis, monorail et glissière d'eau, canaux, support en béton, contour des rails visés.
- Release v1.1.0 publiée (Fabric uniquement). Peu testée en jeu selon la release.
