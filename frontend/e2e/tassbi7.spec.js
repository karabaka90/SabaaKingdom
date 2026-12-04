import { expect, test } from '@playwright/test';

/**
 * Parcours TASSBI7 en affichage mobile.
 * - Les tests « sans API » ne nécessitent que le front.
 * - Le test « groupes » nécessite le backend (E2E_WITH_API=1).
 * La reconnaissance vocale réelle n'est PAS testée ici (pas de micro) : seul le repli « non supporté » l'est.
 */
test.use({ viewport: { width: 390, height: 800 }, hasTouch: true });

const SHOTS = process.env.TASSBI7_SHOTS_DIR;
async function shot(page, name) {
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/${name}.png`, fullPage: false });
}

test.beforeEach(async ({ page }) => {
  await page.addInitScript(() => {
    try {
      localStorage.setItem('sabaaUiLanguage', 'FRENCH');
    } catch {
      /* ignore */
    }
  });
});

test('carte d’accueil -> compteur tactile, annulation et persistance locale', async ({ page }) => {
  await page.goto('/');
  await expect(page.getByTestId('tassbi7-home-card')).toBeVisible();
  await shot(page, '01-home-card');
  await page.getByTestId('tassbi7-card-cta').click();
  await expect(page).toHaveURL(/\/tassbi7$/);

  const counter = page.getByTestId('tassbi7-counter');
  const value = page.getByTestId('tassbi7-counter-value');
  await expect(value).toHaveText('0');
  await counter.click();
  await counter.click();
  await counter.click();
  await expect(value).toHaveText('3');
  await expect(page.getByTestId('tassbi7-total-value')).toHaveText('3');
  await page.getByTestId('tassbi7-undo').click();
  await expect(value).toHaveText('2');
  await shot(page, '02-counter');

  await page.reload();
  await expect(page.getByTestId('tassbi7-counter-value')).toHaveText('2'); // compteur du jour conservé localement

  // Aucun appel au backend en usage individuel.
  const apiCalls = [];
  page.on('request', (r) => r.url().includes('/api/tassbi7') && apiCalls.push(r.url()));
  await page.getByTestId('tassbi7-counter').click();
  await page.waitForTimeout(300);
  expect(apiCalls).toEqual([]);
});

test('changement de dhikr et compteurs séparés', async ({ page }) => {
  await page.goto('/tassbi7');
  await page.getByTestId('tassbi7-counter').click();
  await page.getByTestId('tassbi7-selector').click();
  await shot(page, '03-selector');
  await page.getByTestId('tassbi7-option-alhamdulillah').click();
  await expect(page.getByTestId('tassbi7-counter-value')).toHaveText('0');
  await page.getByTestId('tassbi7-counter').click();
  await expect(page.getByTestId('tassbi7-total-value')).toHaveText('2');
});

test('adhkar du matin : lecteur et référence affichée', async ({ page }) => {
  await page.goto('/tassbi7');
  await page.getByRole('link', { name: /Adhkar du matin/ }).click();
  await expect(page).toHaveURL(/\/tassbi7\/adhkar\?c=morning/);
  await expect(page.getByTestId('tassbi7-reader')).toBeVisible();
  await expect(page.getByTestId('tassbi7-reader-ar')).not.toBeEmpty();
  await shot(page, '04-reader');
  await page.getByTestId('tassbi7-reader-count').click();
  await page.getByTestId('tassbi7-reader-back').click();
  await expect(page.getByTestId('tassbi7-collection')).toBeVisible();
  await shot(page, '05-collection');
});

test('mérite du dhikr : hadith sous le compteur, mis à jour au changement de dhikr, hors ligne', async ({ page, context }) => {
  await page.goto('/tassbi7');
  const card = page.getByTestId('tassbi7-virtue');
  // Fermée par défaut : seule la référence est visible ; le clic développe.
  await expect(page.getByTestId('tassbi7-virtue-sub')).toHaveText('Sahih Muslim · N° 2137a');
  await expect(page.getByTestId('tassbi7-virtue-ar')).toHaveCount(0);
  await page.getByTestId('tassbi7-virtue-toggle').click();
  await expect(card).toContainText('Le mérite de ce dhikr');
  await expect(card).toContainText('فضل هذا الذكر');
  await expect(page.getByTestId('tassbi7-virtue-ar')).toContainText('أَحَبُّ الْكَلَامِ إِلَى اللَّهِ أَرْبَعٌ');
  await expect(card).toContainText('Samura ibn Jundub');
  await expect(card).toContainText('Sahih Muslim · N° 2137a');
  await expect(card).toContainText('حديث صحيح');
  await expect(page.getByTestId('tassbi7-virtue-link')).toHaveAttribute('href', 'https://sunnah.com/muslim:2137a');
  await expect(page.getByTestId('tassbi7-virtue-goal')).toHaveCount(0); // aucun nombre cité : pas d'objectif religieux
  await shot(page, '09-virtue-default');

  // Le comptage reste intact à côté de la carte.
  await page.getByTestId('tassbi7-counter').click();
  await expect(page.getByTestId('tassbi7-counter-value')).toHaveText('1');

  // Hors ligne : le contenu est embarqué, le changement de dhikr fonctionne toujours.
  await context.setOffline(true);
  await page.getByTestId('tassbi7-selector').click();
  await page.getByTestId('tassbi7-option-subhan-allah-wa-bihamdih').click();
  await expect(page.getByTestId('tassbi7-virtue-ar')).toContainText('مَنْ قَالَ سُبْحَانَ اللَّهِ وَبِحَمْدِهِ');
  await expect(card).toContainText('Abu Hurayra');
  await expect(card).toContainText('N° 6405');
  await expect(card).toContainText('Hadith 1 / 2');
  await expect(page.getByTestId('tassbi7-virtue-goal')).toContainText('0 / 100');
  await page.getByTestId('tassbi7-counter').click();
  await page.getByTestId('tassbi7-counter').click();
  await expect(page.getByTestId('tassbi7-virtue-goal')).toContainText('2 / 100');
  await shot(page, '10-virtue-goal');
  await page.getByTestId('tassbi7-virtue-next').click();
  await expect(card).toContainText('N° 6406');
  await expect(page.getByTestId('tassbi7-virtue-goal')).toHaveCount(0);
  await context.setOffline(false);

  // Réduire / développer (mémorisé).
  await page.getByTestId('tassbi7-virtue-toggle').click();
  await expect(page.getByTestId('tassbi7-virtue-ar')).toHaveCount(0);
  await page.reload();
  await expect(page.getByTestId('tassbi7-virtue-ar')).toHaveCount(0);
  await expect(page.getByTestId('tassbi7-virtue-sub')).toHaveText('Sahih al-Bukhari · N° 6405');
  await page.getByTestId('tassbi7-virtue-toggle').click();
  await expect(page.getByTestId('tassbi7-virtue-ar')).toBeVisible();
});

test('mérite : la prière sur le Prophète précise sa portée générale ; l’istighfar cite 100 sans bloquer', async ({ page }) => {
  await page.goto('/tassbi7');
  await page.getByTestId('tassbi7-virtue-toggle').click();
  await page.getByTestId('tassbi7-selector').click();
  await page.getByTestId('tassbi7-option-salat-nabi').click();
  await expect(page.getByTestId('tassbi7-virtue')).toContainText('mérite général de la prière');
  await page.getByTestId('tassbi7-selector').click();
  await page.getByTestId('tassbi7-option-astaghfirullah-wa-atubu').click();
  await expect(page.getByTestId('tassbi7-virtue')).toContainText('N° 6307');
  await expect(page.getByTestId('tassbi7-virtue-goal')).toHaveCount(0); // « plus de 70 » n'est pas un objectif
  await page.getByTestId('tassbi7-selector').click();
  await page.getByTestId('tassbi7-option-astaghfirullah').click();
  await expect(page.getByTestId('tassbi7-virtue-goal')).toContainText('0 / 100');
});

test('mérite : titre et libellés en interface arabe', async ({ page }) => {
  await page.addInitScript(() => localStorage.setItem('sabaaUiLanguage', 'ARABIC'));
  await page.goto('/tassbi7');
  await page.getByTestId('tassbi7-virtue-toggle').click();
  await expect(page.getByTestId('tassbi7-virtue')).toContainText('فضل هذا الذكر');
  await expect(page.getByTestId('tassbi7-virtue')).toContainText('الراوي');
  await shot(page, '11-virtue-rtl');
});

test('adhkar : les versets coraniques sont distingués des hadiths (sourate et versets)', async ({ page }) => {
  await page.goto('/tassbi7/adhkar?c=morning');
  await expect(page.getByTestId('tassbi7-source-type').first()).toHaveText('Verset coranique');
  await expect(page.getByTestId('tassbi7-quran-ref').first()).toContainText('Al-Baqarah (2)');
});

test('micro : repli propre quand la reconnaissance vocale n’existe pas', async ({ page }) => {
  await page.addInitScript(() => {
    delete window.SpeechRecognition;
    delete window.webkitSpeechRecognition;
  });
  await page.goto('/tassbi7');
  await page.getByTestId('tassbi7-mic').click();
  await expect(page.getByTestId('tassbi7-voice-message')).toContainText('pas disponible');
  await expect(page.getByTestId('tassbi7-counter')).toBeEnabled(); // le comptage manuel reste possible
});

test('RTL : l’interface arabe passe en direction droite-gauche', async ({ page }) => {
  await page.addInitScript(() => localStorage.setItem('sabaaUiLanguage', 'ARABIC'));
  await page.goto('/tassbi7');
  await expect(page.locator('html')).toHaveAttribute('dir', 'rtl');
  await expect(page.getByTestId('tassbi7-shell')).toBeVisible();
  await shot(page, '06-rtl');
});

test.describe('groupes (backend requis)', () => {
  test.skip(!process.env.E2E_WITH_API, 'nécessite le backend (E2E_WITH_API=1)');

  test('créer un groupe, activer le partage, voir le total collectif, quitter', async ({ page }) => {
    await page.goto('/tassbi7');
    await page.getByTestId('tassbi7-counter').click();
    await page.getByTestId('tassbi7-counter').click();
    await page.getByTestId('tassbi7-tab-friends').click();
    await page.getByTestId('tassbi7-create-group').click();
    await expect(page.getByTestId('tassbi7-invite')).toBeVisible();
    await expect(page.getByTestId('tassbi7-collective-total')).toHaveText('0'); // partage désactivé par défaut
    await page.getByTestId('tassbi7-sharing-toggle').check();
    await expect(page.getByTestId('tassbi7-collective-total')).toHaveText('2', { timeout: 20_000 });
    await shot(page, '07-group');

    const link = await page.getByTestId('tassbi7-invite').locator('input').inputValue();
    expect(link).toMatch(/\/tassbi7\/g\/[A-Za-z0-9_-]{20,}$/);

    // Masquer : le total retombe à zéro.
    await page.getByTestId('tassbi7-sharing-toggle').uncheck();
    await expect(page.getByTestId('tassbi7-collective-total')).toHaveText('0', { timeout: 10_000 });

    page.once('dialog', (d) => d.accept());
    await page.getByTestId('tassbi7-leave').click();
    await expect(page.getByTestId('tassbi7-create-group')).toBeVisible();
  });

  test('deux amis : le second rejoint par le lien, le total collectif s’additionne en direct', async ({ browser }) => {
    const ctxA = await browser.newContext({ viewport: { width: 390, height: 800 }, locale: 'fr-FR' });
    const ctxB = await browser.newContext({ viewport: { width: 390, height: 800 }, locale: 'fr-FR' });
    const a = await ctxA.newPage();
    const b = await ctxB.newPage();
    try {
      await a.goto('/tassbi7');
      await a.getByTestId('tassbi7-counter').click();
      await a.getByTestId('tassbi7-tab-friends').click();
      await a.getByTestId('tassbi7-create-group').click();
      await a.getByTestId('tassbi7-sharing-toggle').check();
      await expect(a.getByTestId('tassbi7-collective-total')).toHaveText('1', { timeout: 20_000 });
      const link = await a.getByTestId('tassbi7-invite').locator('input').inputValue();
      const path = new URL(link).pathname;

      await b.goto(path);
      // B rejoint SANS nom : le nom par défaut s'affiche d'abord.
      await b.getByTestId('tassbi7-join-share').check();
      await b.getByTestId('tassbi7-join-submit').click();
      await expect(b).toHaveURL(/\/tassbi7\/friends$/);
      await b.getByTestId('tassbi7-tab-tasbih').click();
      for (let i = 0; i < 3; i += 1) await b.getByTestId('tassbi7-counter').click();
      // Puis B enregistre son prénom sur son appareil : A doit voir ce nom, pas « Ami ».
      await b.getByTestId('tassbi7-greeting').click();
      await b.getByTestId('tassbi7-name-input').fill('Amina');
      await b.getByRole('button', { name: 'Enregistrer' }).click();
      await b.getByTestId('tassbi7-tab-friends').click();
      // Mise à jour par signal temps réel (sans polling) : A voit 1 + 3.
      await expect(a.getByTestId('tassbi7-collective-total')).toHaveText('4', { timeout: 30_000 });
      await expect(a.locator('.tx7-members')).toContainText('Amina', { timeout: 30_000 });
      await expect(a.locator('.tx7-members__name', { hasText: /^Ami$/ })).toHaveCount(0);
      await shot(a, '08-two-friends');
    } finally {
      await ctxA.close();
      await ctxB.close();
    }
  });

  test('lien d’invitation invalide : message neutre', async ({ page }) => {
    await page.goto('/tassbi7/g/' + 'x'.repeat(43));
    await page.getByTestId('tassbi7-join-submit').click();
    await expect(page.getByTestId('tassbi7-join-error')).toBeVisible();
  });
});
