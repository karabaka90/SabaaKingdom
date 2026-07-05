import { test, expect } from '@playwright/test';

const UI_LANG_KEY = 'sabaaUiLanguage';

test.beforeEach(async ({ page }) => {
  await page.goto('/');
  await page.evaluate((key) => localStorage.removeItem(key), UI_LANG_KEY);
});

test.describe('i18n — changement de langue interface', () => {
  test('accueil : français par défaut, puis anglais et arabe (RTL)', async ({ page }) => {
    await page.goto('/');
    await expect(page.getByTestId('home-page')).toBeVisible();
    await page.getByTestId('home-mode-narrator').click();

    await expect(page.getByRole('heading', { name: /Quiz en temps réel/i })).toBeVisible();
    await expect(page.getByTestId('home-submit')).toHaveText(/Créer la session/i);

    await page.getByTestId('home-language').selectOption('ENGLISH');
    await expect(page.getByRole('heading', { name: /Real-time quiz/i })).toBeVisible();
    await expect(page.getByTestId('home-submit')).toHaveText(/Create session/i);
    await expect(page.locator('html')).toHaveAttribute('lang', 'en');
    await expect(page.locator('html')).toHaveAttribute('dir', 'ltr');

    await page.getByTestId('home-language').selectOption('ARABIC');
    await expect(page.getByRole('heading', { name: /اختبار مباشر/ })).toBeVisible();
    await expect(page.getByTestId('home-submit')).toHaveText(/إنشاء الجلسة/);
    await expect(page.locator('html')).toHaveAttribute('lang', 'ar');
    await expect(page.locator('html')).toHaveAttribute('dir', 'rtl');
  });

  test('menu header : langue persistée sur la page connexion', async ({ page }) => {
    await page.goto('/connexion');
    await expect(page.getByTestId('app-login-page')).toBeVisible();
    await expect(page.getByRole('heading', { name: /Connexion/i })).toBeVisible();

    await page.locator('.auth-menu-trigger').click();
    await expect(page.getByTestId('header-ui-language')).toBeVisible();
    await page.getByTestId('header-ui-language').selectOption('ENGLISH');

    await expect(page.getByRole('heading', { name: /Log in/i })).toBeVisible();
    await expect(page.getByRole('button', { name: /Sign in/i })).toBeVisible();
    await expect(page.getByRole('link', { name: /Create an account/i })).toBeVisible();

    await page.goto('/inscription');
    await expect(page.getByRole('heading', { name: /Sign up/i })).toBeVisible();
    await page.goto('/connexion');
    await expect(page.getByRole('heading', { name: /Log in/i })).toBeVisible();
  });

  test('footer et inscription : textes traduits en anglais', async ({ page }) => {
    await page.goto('/');
    await page.getByTestId('home-mode-narrator').click();
    await page.getByTestId('home-language').selectOption('ENGLISH');

    await expect(page.getByTestId('footer-login')).toHaveText(/Log in/i);
    await expect(page.getByTestId('footer-register')).toHaveText(/Sign up/i);

    await page.goto('/inscription');
    await expect(page.getByTestId('register-choice-page')).toBeVisible();
    await expect(page.getByRole('heading', { name: /Sign up/i })).toBeVisible();
    await expect(page.getByTestId('register-choice-simple')).toBeVisible();
  });

  test('MalekGPT : libellés en arabe', async ({ page }) => {
    await page.goto('/');
    await page.getByTestId('home-mode-narrator').click();
    await page.getByTestId('home-language').selectOption('ARABIC');

    await page.getByTestId('malekgpt-fab').click();
    await expect(page.getByTestId('malekgpt-panel')).toBeVisible();
    await expect(page.getByRole('textbox', { name: /سؤال لـ MalekGPT/i })).toBeVisible();
    await expect(page.getByRole('button', { name: /إرسال/i })).toBeVisible();
  });
});
