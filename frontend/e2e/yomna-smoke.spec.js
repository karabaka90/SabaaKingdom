import { test, expect } from '@playwright/test';

test.describe('YOMNA — smoke (sans API)', () => {
  test('page /yomna : shell, hero, assets', async ({ page }) => {
    await page.goto('/yomna');
    await expect(page.getByTestId('yomna-page')).toBeVisible({ timeout: 15_000 });

    await expect(page.locator('.yomna-hero-banner')).toBeVisible();
    await expect(page.locator('.yomna-hero-banner__logo')).toBeVisible();
    await expect(page.locator('.yomna-quote-decor__image')).toBeVisible();

    const logoOk = await page.locator('.yomna-hero-banner__logo').evaluate(
      (img) => img.complete && img.naturalWidth > 0
    );
    expect(logoOk).toBe(true);

    const quoteOk = await page.locator('.yomna-quote-decor__image').evaluate(
      (img) => img.complete && img.naturalWidth > 0
    );
    expect(quoteOk).toBe(true);
  });

  test('page /yomna/regles : navigation et retour', async ({ page }) => {
    await page.goto('/yomna');
    await expect(page.getByTestId('yomna-page')).toBeVisible({ timeout: 15_000 });

    await page.getByTestId('yomna-regles-link').click();
    await expect(page).toHaveURL(/\/yomna\/regles/);
    await expect(page.getByTestId('yomna-regles-page')).toBeVisible();

    await page.getByTestId('yomna-regles-back').click();
    await expect(page).toHaveURL(/\/yomna$/);
  });

  test('redirect /hifz → /yomna', async ({ page }) => {
    await page.goto('/hifz');
    await expect(page).toHaveURL(/\/yomna$/);
    await expect(page.getByTestId('yomna-page')).toBeVisible({ timeout: 15_000 });
  });
});
