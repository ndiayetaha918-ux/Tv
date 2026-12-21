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

- **2 · Veille** : grande horloge seule sur le fond vidéo nature en boucle, logo IVLO TV ; OK ouvre l'accueil.
- **5 · Accueil** : liste des reprises de toutes les apps, grand cadre "On reprend ?" avec un bord en verre liquide (image pré-floutée, aucun flou calculé en direct) et un ambilight discret, rangée "Mes applications" où l'app choisie remonte avec l'anneau, un reflet et un point. Fond fixe au choix parmi 4 (touche W) : Graphite, Ardoise, Dunes, Brume, en 3840×2160. La rangée ne glisse que quand le focus approche d'un bord (transform GPU), avec un fondu latéral du côté où des icônes dépassent.

La veille a une vidéo en boucle (`vid/veille.mp4`, 20 s, 1080p30, aurore sur un lac de montagne), mise en pause sur tous les autres écrans et quand l'onglet est caché. L'accueil a un fond fixe : le verre n'a pas à se recalculer à chaque image de vidéo. `img/live-poster.jpg` sert d'image de secours.
- **1 · Reprendre**, **3 · Grille**, **4 · Halo** : variantes.

## Faisabilité sur Android TV

| Élément | Source réelle |
|---|---|
| Apps, icônes, bannières | `PackageManager` (catégorie `LEANBACK_LAUNCHER`) |
| "En cours sur vos apps" | Canal système Watch Next (`TvContractCompat.WatchNextPrograms`) : titre, épisode, image, position. À vérifier sur la TV : la lecture des programmes des autres apps peut exiger une permission système. Repli : dernières apps ouvertes via `UsageStatsManager` (accordable par ADB). |
| Météo | API sans clé, par exemple Open-Meteo |
| Wi-Fi, Paramètres | `Settings.ACTION_WIFI_SETTINGS`, `Settings.ACTION_SETTINGS` |
| Fond vidéo | Lecture matérielle (ExoPlayer), moins coûteuse qu'une animation |

Les contenus affichés sont des exemples. Prime Video, Disney+ et Arte ne figurent pas dans Simple Icons ; sur la TV, les icônes viendront des apps installées.

## Visuels

Tous les fonds, vignettes et la vidéo de fond sont générés (canvas + ffmpeg). Logos : simple-icons (CC0).
