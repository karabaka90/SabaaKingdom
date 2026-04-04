import { test, expect } from '@playwright/test';

test.describe('Démo produit — Parcours visiteur (sans API)', () => {
  test('accueil : quiz temps réel, modes Narrateur / Rejoindre', async ({ page }) => {
    await page.goto('/');
    await expect(page.getByTestId('home-page')).toBeVisible();
    await expect(page.getByRole('heading', { name: /Quiz en temps réel/i })).toBeVisible();
    await page.getByTestId('home-mode-join').click();
    await expect(page.getByPlaceholder(/Code session/i)).toBeVisible();
    await page.getByTestId('home-mode-narrator').click();
    await expect(page.getByTestId('home-language')).toBeVisible();
  });

  test('navigation vers la page Tarifs', async ({ page }) => {
    await page.goto('/');
    await page.getByTestId('home-pricing-link').click();
    await expect(page).toHaveURL(/\/pricing/);
    await expect(page.getByTestId('pricing-page')).toBeVisible();
    await expect(page.getByRole('heading', { name: /Tarifs Sabaa/i })).toBeVisible();
  });

  test('pied de page — Mentions légales et Politique de confidentialité', async ({ page }) => {
    await page.goto('/');
    await page.getByTestId('footer-mentions').click();
    await expect(page.getByTestId('mentions-legales-page')).toBeVisible();
    await page.goto('/');
    await page.getByTestId('footer-privacy').click();
    await expect(page.getByTestId('politique-confidentialite-page')).toBeVisible();
  });

  test('MalekGPT — ouverture du panneau assistant RAG', async ({ page }) => {
    await page.goto('/');
    await page.getByTestId('malekgpt-fab').click();
    await expect(page.getByTestId('malekgpt-panel')).toBeVisible();
    await expect(page.getByRole('textbox', { name: /question pour MalekGPT/i })).toBeVisible();
  });

  test('Dashboard admin — écran de connexion', async ({ page }) => {
    await page.goto('/dashboard');
    await expect(page.getByTestId('dashboard-login-page')).toBeVisible();
    await expect(page.getByTestId('dashboard-login-form')).toBeVisible();
  });
});

test.describe('Démo produit — Parcours narrateur (nécessite API backend)', () => {
  test('créer une session et atteindre le lobby', async ({ page }) => {
    test.skip(!process.env.E2E_WITH_API, 'Lancer le backend puis : E2E_WITH_API=1 npm run test:e2e');
    await page.goto('/');
    await page.getByTestId('home-firstname').fill('DemoPresentation');
    await page.getByTestId('home-submit').click();
    await expect(page).toHaveURL(/\/play\//, { timeout: 60000 });
    await expect(page.getByRole('heading', { name: /Session/ })).toBeVisible({ timeout: 60000 });
  });
});
