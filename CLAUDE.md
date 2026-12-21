# Consignes pour Claude (La Papeterie - Parc)

Mod Fabric 1.20.1 (id `lapapeterie_parc`, auteur Bready) : décors de parc d'attractions et montagnes russes. Code dans `src/main/java`, build dans `fabric/`.

- Réponses en français, courtes et directes.
- Après chaque `git pull` : lire les nouvelles entrées de `JOURNAL.md` et les résumer à Yahiito.
- Après chaque push : ajouter en haut de `JOURNAL.md` une entrée (date, version, auteur, ce qui change, ce qui n'est pas testé, points d'attention), sans secret.
- Commits : `--author="Yahiito <Yahiito@users.noreply.github.com>"`, trailer `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`. Jamais `git commit -a` : ajouter les fichiers un par un.
- Ne jamais pousser un changement local de `fabric/build.gradle` (chemin vers le jar Create du modpack).
- README mis à jour à chaque version publiée.
- Une seule release GitHub gardée par dépôt (tags gardés). Build : `./gradlew -p fabric build`.
- Tests uniquement dans le launcher officiel (profil « Minecolonie - Test »), ne jamais relancer Minecraft.
