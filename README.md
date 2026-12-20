# Launchers TV

Prototype de 5 écrans d'accueil pour TV : `index.html` (HTML, CSS, JS, sans framework), `logos.js` (logos Simple Icons, CC0) et `img/` (fonds d'écran et visuels JPEG générés).

| Touche | Action |
|---|---|
| Flèches | Naviguer (navigation spatiale, comme une télécommande) |
| OK / Entrée | Ouvrir |
| Retour / Échap | Fermer le tiroir, revenir au départ |
| 1 à 5 | Changer de design (`#reprendre`, `#horloge`, `#grille`, `#halo`, `#reprise`) |
| L | Mode léger : supprime le flou et fige le contour animé (TV peu puissante) |
| F | Compteur FPS |

- **1 · Reprendre** : grande carte "On reprend ?" avec le dernier programme, YouTube et Netflix à droite, rangée "Mes apps".
- **2 · Horloge** : date, grande heure, météo, dock d'apps essentielles, bouton Apps qui ouvre le tiroir.
- **3 · Grille** : raccourcis, grande heure, Wi-Fi et Paramètres en icônes ; flèche bas pour faire monter la rangée horizontale d'apps.
- **4 · Halo** : rangée "On reprend ?" multi-apps, le fond prend la couleur de l'élément sélectionné, dock en verre.
- **5 · Reprise** : le grand cadre de 1 avec la liste des reprises de toutes les apps ; le cadre et la teinte suivent l'élément choisi.

Le rendu est calé sur 1920×1080 et mis à l'échelle de la fenêtre. Les contenus (titres, météo, réseau) sont des exemples. Prime Video, Disney+ et Arte ne figurent pas dans Simple Icons ; sur la TV, les icônes viendront des apps installées.
