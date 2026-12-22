# Quiz Face au Nucléaire — Les Voix du Nucléaire

Application **Android native** et **application Web statique** (100 % en français, sans backend) aux couleurs de l’association **Les Voix du Nucléaire**, s’appuyant sur les **103 fiches publiques** de [faceaunucleaire.fr](https://faceaunucleaire.fr/) et partageant la **même banque de 206 questions QCM** (`quiz_catalog.json`).

## Contenu du dépôt

- **`app/`** — Application Android native (Kotlin, Jetpack Compose, Material 3, Room, DataStore).
- **`web/`** — Application Web statique prête pour GitHub Pages / Infomaniak (HTML5, Vanilla CSS, ES Modules, `localStorage`, export/import JSON).
- **`tools/`** — Scripts Python pour :
  - extraire les fiches publiques (`tools/scrape_fact_sheets.py`),
  - fusionner, valider et générer les catalogues identiques Android + Web (`tools/build_catalog.py`),
  - publier le dossier `web/` sur la branche `gh-pages` (`tools/deploy_gh_pages.sh`).
- **`docs/draft_questions_review.md`** — Document de relecture scientifique des 206 questions (brouillon `draft_ai`) regroupées par catégorie pour les bénévoles.

## Mettre à jour le catalogue (Android + Web en une fois)

```bash
python3 tools/build_catalog.py --validate
```

Cette commande met à jour à l’identique :
- `app/src/main/assets/quiz_catalog.json`
- `web/data/quiz_catalog.json`
- `docs/draft_questions_review.md`

## Tests

```bash
# Tests unitaires Web (Node.js)
node --test web/tests/quiz-engine.test.mjs

# Tests unitaires Android (JUnit + Robolectric)
./gradlew testDebugUnitTest
```

## Publication GitHub Pages

Le script `tools/deploy_gh_pages.sh` met à jour la branche `gh-pages` avec uniquement les fichiers statiques de `web/` et un fichier `.nojekyll` :

```bash
./tools/deploy_gh_pages.sh
git push -u origin main
git push -u origin gh-pages
```

URL prévue une fois GitHub Pages activé sur la branche `gh-pages` (racine `/`) :
`https://ppravier-ppr.github.io/face-au-nucleaire-quiz/`
