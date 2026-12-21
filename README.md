# Launchers TV

Prototype d'écrans d'accueil pour TV : `index.html` (HTML, CSS, JS, sans framework), `logos.js` (logos Simple Icons, CC0) et `img/` (fonds d'écran et visuels JPEG).

Parcours principal : **Veille (2)** puis OK, **Accueil (5)**. Retour depuis l'accueil ramène en veille, comme 2 minutes sans action.

| Touche | Action |
|---|---|
| Flèches | Naviguer (navigation spatiale, comme une télécommande) |
| OK / Entrée | Ouvrir ; en veille, ouvre l'accueil |
| Retour / Échap | Fermer le tiroir, revenir au départ, puis en veille |
| 1 à 5 | Changer d'écran (`#reprendre`, `#veille`, `#grille`, `#halo`, `#accueil`) |
| L | Mode léger : supprime le flou et fige les animations décoratives |
| F | Compteur FPS |

- **2 · Veille** : photo fixe (`img/veille-photo.jpg`, à déposer sur l'appareil, non versionnée), horloge en bas à gauche, logo IVLO TV ; OK ouvre l'accueil.
- **5 · Accueil** : liste des reprises de toutes les apps, grand cadre "On reprend ?" avec un bord en verre liquide et un ambilight discret, rangée "Mes applications" où l'app choisie remonte avec l'anneau, un reflet et un point. 4 fonds au choix (touche W) : Montagne (par défaut), Prisme, Bulle, Ruban. La rangée ne glisse que quand le focus approche d'un bord (transform GPU), avec un fondu latéral du côté où des icônes dépassent.

Allègement pour une TV peu puissante (mesuré dans un navigateur sans carte graphique, accueil au repos : 15 puis 60 images/s) :
- aucune vidéo : la veille est une photo fixe ;
- verre « figé » sur l'accueil : le fond étant fixe, son flou est calculé une fois (`fond-N-b.jpg`) et chaque panneau en affiche sa portion, au lieu d'un `backdrop-filter` recalculé à chaque image ;
- bord en verre du cadre "On reprend ?" intégré à l'image (`c*-hero.jpg`) : un seul calque à fondre au changement de reprise ;
- l'anneau ne tourne que sur les petits éléments ; fixe sur les grands cadres ;
- plus de teinte colorée animée sous le verre de l'accueil.
- **1 · Reprendre**, **3 · Grille**, **4 · Halo** : variantes.

## Application Android TV : `android/`

Lanceur natif (Java, vues Android de base, sans bibliothèque), pensé pour la TV cible : Android TV 14, Cortex-A53 x4, Mali-450 MP2, 1 Go.

| Écran | Contenu réel |
|---|---|
| Accueil | Dernière reprise en grand cadre, liste « En cours sur vos apps » (une entrée par app, la plus récente d'abord, sans heure), dock « Mes applications » avec seulement les apps installées, puis Sources, Chaînes TV, Fond d'écran, Nettoyage et « + » (Play Store). Barre du haut : Sources, Wi-Fi, Paramètres, météo, heure. |
| Sources | Entrées du téléviseur (HDMI 1, HDMI 2, AV, antenne) lues dans `TvInputManager`. |
| Chaînes TV | Ouvre l'application de télévision du téléviseur. |
| Reprendre | « À suivre » d'Android TV si la TV le partage, sinon statistiques d'usage (accordées par ADB), sinon historique interne du lanceur. |
| Fond d'écran | Fonds fournis + photos de la TV et des clés USB, pour l'accueil ou la veille. |
| Veille | Photo plein écran, heure, date et météo en bas à gauche. Après 2 min sans touche sur l'accueil, et comme économiseur d'écran système (« IVLO Veille »). |
| Nettoyage | Mémoire et stockage libres, état de l'ADB réseau, apps superflues présentes sur la TV (fiche Android → « Désactiver », réversible). |

Légèreté : aucun flou en direct (fond flouté une fois au quart de sa taille, chaque panneau en montre sa portion), grand cadre composé une fois par reprise hors du fil principal, focus par transformation GPU, anneau fixe, horloge mise à jour par le signal minute du système, météo une fois par heure au plus, rien d'animé en continu (la pastille « OK » de la veille respire quelques secondes puis se fige).

Réglages dans `android/app/src/main/res/values/config.xml` : ordre de tête du dock, apps masquées, position météo, délai de veille.

Compilation : `cd android && gradle assembleRelease` (SDK Android 34). Photo de veille par défaut : `android/app/src/main/assets/veille.jpg`, non versionnée ; sans elle, la veille prend le fond de l'accueil. Captures hors appareil : `gradle testDebugUnitTest -Dshots=dossier`.

### Installation

**Avec l'ADB réseau** (beaucoup de TV HiSilicon l'ouvrent d'origine sur le port 5555, même sans menu « Débogage ») : depuis un ordinateur du même réseau, avec Android platform-tools.

```
bash tools/ivlo.sh check 192.168.1.11     # si ça répond, tout est automatisable
bash tools/ivlo.sh backup
bash tools/ivlo.sh install ivlo-tv.apk    # installe, donne les accès, accueil + veille
bash tools/ivlo.sh clean sur              # apps sans risque, par lots de 5, capture entre chaque lot
bash tools/ivlo.sh clean choix            # assistant, Chromecast, apps de streaming : une question par app
bash tools/ivlo.sh perf                   # animations à 0,5x
bash tools/ivlo.sh reboot
bash tools/ivlo.sh restore                # tout réactiver si besoin
```

Le script ne désinstalle jamais rien (`pm disable-user --user 0`), lance une seule commande `pm` par appel, refuse les paquets protégés (système, Play, Google Play Services, réseau, HDMI, tuner, télécommande, Bluetooth, clavier, fournisseurs de données, interfaces constructeur) et garde un journal de restauration. La liste vient de `android/app/src/main/res/raw/clean_list.txt`, la même que l'écran Nettoyage.

**Sans ADB** : copier `ivlo-tv.apk` sur une clé USB, l'ouvrir sur la TV avec un gestionnaire de fichiers (autoriser « Sources inconnues » pour celui-ci), puis appuyer sur HOME et choisir IVLO TV si la TV le propose. Le nettoyage se fait alors depuis l'écran Nettoyage d'IVLO TV. Si la TV ne propose pas de choisir l'accueil, IVLO TV reste lançable depuis la liste des apps ; le remplacement complet de l'accueil demande l'ADB.

## Faisabilité sur Android TV

| Élément | Source réelle |
|---|---|
| Apps, icônes, bannières | `PackageManager` (catégorie `LEANBACK_LAUNCHER`) |
| "En cours sur vos apps" | Canal système Watch Next (`TvContractCompat.WatchNextPrograms`) : titre, épisode, image, position. À vérifier sur la TV : la lecture des programmes des autres apps peut exiger une permission système. Repli : dernières apps ouvertes via `UsageStatsManager` (accordable par ADB). |
| Météo | API sans clé, par exemple Open-Meteo |
| Wi-Fi, Paramètres | `Settings.ACTION_WIFI_SETTINGS`, `Settings.ACTION_SETTINGS` |
| Verre | Flou du fond calculé une fois (RenderEffect ou bitmap pré-flouté), jamais à chaque image |

Les contenus affichés sont des exemples. Prime Video, Disney+ et Arte ne figurent pas dans Simple Icons ; sur la TV, les icônes viendront des apps installées.

## Visuels

Vignettes générées (canvas). Fonds de l'accueil fournis par l'utilisateur. Logos : simple-icons (CC0).
