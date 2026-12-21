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
- **5 · Accueil** : liste des reprises de toutes les apps, grand cadre "On reprend ?" avec un bord en verre liquide et un ambilight discret, rangée "Mes applications" où l'app choisie remonte avec l'anneau, un reflet et un point. 3 fonds au choix (touche W) : Prisme, Bulle, Ruban. La rangée ne glisse que quand le focus approche d'un bord (transform GPU), avec un fondu latéral du côté où des icônes dépassent.

Allègement pour une TV peu puissante (mesuré dans un navigateur sans carte graphique, accueil au repos : 15 puis 60 images/s) :
- aucune vidéo : la veille est une photo fixe ;
- verre « figé » sur l'accueil : le fond étant fixe, son flou est calculé une fois (`fond-N-b.jpg`) et chaque panneau en affiche sa portion, au lieu d'un `backdrop-filter` recalculé à chaque image ;
- bord en verre du cadre "On reprend ?" intégré à l'image (`c*-hero.jpg`) : un seul calque à fondre au changement de reprise ;
- l'anneau ne tourne que sur les petits éléments ; fixe sur les grands cadres ;
- plus de teinte colorée animée sous le verre de l'accueil.
- **1 · Reprendre**, **3 · Grille**, **4 · Halo** : variantes.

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
