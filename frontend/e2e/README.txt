Tests Playwright — présentation produit
=======================================

1) Installer les navigateurs (une fois) :
   cd frontend
   npx playwright install chromium

2) Lancer le front (dev) sur le port 5173 (ou laisser Playwright le démarrer si aucun serveur).

3) Tests sans backend (navigation, MalekGPT, login dashboard) :
   npm run test:e2e

4) Tests avec création de session (backend sur http://localhost:8080 + proxy Vite) :
   PowerShell :
   $env:E2E_WITH_API='1'; npm run test:e2e

5) Rapport HTML après test :
   npx playwright show-report

6) Mode UI interactif :
   npm run test:e2e:ui
