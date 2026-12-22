# Quiz Face au Nucléaire — Application Web

Application web statique (100 % en français, sans backend) aux couleurs de **Les Voix du Nucléaire**, partageant **exactement le même catalogue** `quiz_catalog.json` (103 fiches et 206 questions QCM) que l’application Android.

## Structure

- `index.html` — Page principale sémantique avec dialogues modaux natifs (`<dialog closedby="any">`).
- `css/styles.css` — Système de design aux couleurs officielles (`#003B48`, `#177C8A`, `#C34167`, `#F5EADE`) avec la police `DM Sans` embarquée.
- `js/quiz-engine.js` — Logique pure de tirage (10 questions, diversité des fiches, priorité stricte aux erreurs en mode `OLD_ONLY`) et de notation.
- `js/storage.js` — Persistance locale (`localStorage` avec secours mémoire), export/import JSON et réinitialisation.
- `js/app.js` — Contrôleur d’interface (onglets **Quiz**, **Historique**, **Paramètres**).
- `data/quiz_catalog.json` — Catalogue généré en parallèle de `app/src/main/assets/quiz_catalog.json` par `tools/build_catalog.py`.
- `tests/quiz-engine.test.mjs` — Tests unitaires Node.js (`node --test`).

## Lancer en local

```bash
cd /home/antigravity/face-au-nucleaire-quiz
python3 -m http.server 8765 --directory web
```

Puis ouvrir `http://localhost:8765/`.

## Mettre à jour les questions (Web + Android en une fois)

```bash
python3 tools/build_catalog.py --validate
```

Cette commande met à jour **à l’identique** :
- `app/src/main/assets/quiz_catalog.json`
- `web/data/quiz_catalog.json`
- `docs/draft_questions_review.md`

## Déploiement & Catalogue distant partagé

Le dossier `web/` peut être hébergé tel quel sur **Infomaniak** (ex. `faceaunucleaire.fr/quiz-membres/`), **GitHub Pages** ou **Cloudflare Pages**.

Pour pointer l’application vers un `quiz_catalog.json` hébergé sur une autre URL HTTPS (ex. `https://faceaunucleaire.fr/app-data/quiz_catalog.json`), il suffit d’ajouter le paramètre `?catalog=<url>` ou de définir `window.QUIZ_CATALOG_URL` avant le chargement de `app.js`.

## Tests

```bash
node --test web/tests/quiz-engine.test.mjs
```
