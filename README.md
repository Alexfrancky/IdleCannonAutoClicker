# Idle Cannon Auto

Auto-cliqueur Android pour **Idle Cannon** : il repère à l'écran les pickups en forme de losange
et les touche tout seul.

| Pickup | Couleur détectée |
|---|---|
| Money up (pièces) | jaune/or |
| Speed up | gris-bleu clair |
| Attack up | violet |
| Stop time | bleu vif |
| Fiole | vert |
| Diamant | rose |

Chaque type peut être coché/décoché dans l'appli. Les boutons fixes du jeu (x2, trophée, cubes,
dés) et les icônes de power-ups déjà pris (en bas à gauche) sont ignorés.

## Fonctionnement

Service d'accessibilité Android 11+ : `takeScreenshot()` (capture, sans « enregistrement d'écran »)
→ analyse des couleurs et de la forme (losange, pas carré, donc pas de confusion avec les briques)
→ `dispatchGesture()` pour toucher. Aucune connexion Internet, aucune donnée collectée.

## Obtenir l'APK sans Android Studio (GitHub, gratuit)

1. Crée un compte sur github.com puis un dépôt vide (*New repository*).
2. Envoie-y **tout le contenu de ce dossier** (*Add file > Upload files*, depuis un ordinateur,
   en glissant aussi les dossiers `.github`, `app`, `gradle`, `tools`).
3. Onglet **Actions** > « Construire l'APK » > attends la coche verte (3-5 min).
4. Ouvre l'exécution, télécharge **IdleCannonAuto-apk** (en bas), décompresse, récupère `app-debug.apk`.

Autre voie : ouvre le dossier dans **Android Studio** puis *Build > Build APK(s)*.

## Installer et utiliser

1. Installe `app-debug.apk` (autorise « sources inconnues » si demandé).
2. Ouvre **Idle Cannon Auto** > « Activer le service » > active-le dans Accessibilité.
   Android 13+ : si grisé, *Paramètres > Applications > Idle Cannon Auto > ⋮ > Autoriser les
   paramètres restreints*, puis recommence.
3. Lance Idle Cannon. Un **bouton rond rouge (OFF)** flotte à l'écran : touche-le → **vert (ON)**.
   Le chiffre est le nombre de touches effectuées. Glisse-le pour le déplacer.
   Jaune « pause » = le jeu n'est pas affiché.

## Réglages

- **Paquet du jeu** : `com.resurrectedstudio.idlecannon` par défaut. Si ton Idle Cannon est un
  autre jeu, change-le (ou laisse vide pour agir dans toute appli).
- **Intervalle** : 400 ms par défaut (minimum ~350 ms, limite d'Android).

## Limites connues

- Les captures fournies ne montrent en plein jeu que les pièces, la fiole et le diamant. Les
  couleurs de **Speed up, Attack up et Stop time** viennent des icônes déjà ramassées (en bas à
  gauche) : très probablement identiques, mais non vérifié dans l'aire de jeu. Si l'un d'eux n'est
  pas touché, envoie une capture d'écran où il flotte dans l'aire de jeu.
- Un pickup qui chevauche exactement une brique de la même couleur (Stop time sur brique bleue)
  peut être manqué.
- Pendant le mode **Bonus** (pluie de pièces), il n'y a rien à toucher : l'appli n'agit pas.
- Les publicités du jeu s'affichent dans la même appli : mets le bouton sur OFF pendant une pub.

## Tester la détection sur PC

```
javac -d out app/src/main/java/com/autoclick/idlecannon/PickupDetector.java tools/DetectorTest.java
java -cp out DetectorTest dossier_de_captures 360
```
