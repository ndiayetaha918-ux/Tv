# Launchers TV

Prototype de 4 écrans d'accueil pour TV, dans un seul fichier `index.html` (HTML, CSS, JS, sans dépendance hors police Inter).

| Touche | Action |
|---|---|
| Flèches | Naviguer (navigation spatiale, comme une télécommande) |
| OK / Entrée | Ouvrir |
| Retour / Échap | Fermer le tiroir, revenir au départ |
| 1 à 4 | Changer de design (`#reprendre`, `#horloge`, `#grille`, `#halo`) |
| L | Mode léger : supprime le flou et fige le contour animé (TV peu puissante) |
| F | Compteur FPS |

- **1 · Reprendre** : grande carte "On reprend ?" avec le dernier programme, YouTube et Netflix à droite, rangée "Mes apps".
- **2 · Horloge** : date, grande heure, météo, dock d'apps essentielles, bouton Apps qui ouvre le tiroir.
- **3 · Grille** : raccourcis en pilules, heure, Paramètres et Wi-Fi ; flèche bas pour faire défiler toutes les apps.
- **4 · Halo** : rangée "On reprend ?" multi-apps, le fond prend la couleur de l'élément sélectionné, dock en verre.

Le rendu est calé sur 1920×1080 et mis à l'échelle de la fenêtre. Les contenus (titres, météo, réseau) sont des exemples.
