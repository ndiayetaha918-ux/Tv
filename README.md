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

- **2 · Veille** : diaporama des photos de `img/photos/` (non versionnées : à déposer sur l'appareil), cadré sur les visages, avec l'horloge et le logo IVLO TV ; OK ouvre l'accueil.
  - Les visages sont détectés une fois par photo (YuNet/OpenCV ici, ML Kit sur la TV) et le résultat est gardé avec la photo.
  - Photo plus haute que l'écran : elle descend lentement depuis le plus haut possible, sans jamais sortir les visages du cadre.
  - Photo trop petite pour remplir l'écran sans flou, ou gros plan dont le visage ne tiendrait pas : la photo reste entière, posée sur son propre reflet flouté.
  - L'horloge passe du côté opposé aux visages ; seuls transform et opacity sont animés.
- **5 · Accueil** : grand cadre "On reprend ?", liste des reprises de toutes les apps, cadre "On reprend ?" en verre avec ambilight (halo coloré pris sur l'image en cours), rangée "Mes applications" où l'app choisie grossit dans le dock avec un reflet et un point, sans anneau. La rangée ne glisse que quand le focus approche d'un bord (transform GPU), avec un fondu latéral du côté où des icônes dépassent.

L'accueil a une vidéo en boucle (`vid/veille.mp4`, 20 s, 1080p30, aurore sur un lac de montagne), mise en pause sur les autres écrans (veille comprise), quand l'onglet est caché, et sur l'accueil en mode léger. `img/live-poster.jpg` sert d'image de secours.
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

Tous les fonds, vignettes et la vidéo de fond sont générés (canvas + ffmpeg). Les photos personnelles de la veille ne sont pas dans le dépôt. Logos : simple-icons (CC0).
