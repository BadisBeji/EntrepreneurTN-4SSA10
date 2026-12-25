import { expect, test, type Page } from '@playwright/test';
import { mkdir } from 'node:fs/promises';
import { resolve } from 'node:path';
import { execFileSync } from 'node:child_process';

const API = 'http://localhost:8888';
const KEYCLOAK = 'http://localhost:8180';
const repo = resolve(__dirname, '../..');
const screenshots = resolve(repo, 'Documentation/Plan-equipe/preuves/frontend');
const email = 'demo.front.' + Date.now() + '@exemple.tn';
const password = 'Demo#2026Test';
let userId: string | undefined;

async function capture(page: Page, name: string, keepSuccess = false): Promise<void> {
  if (!keepSuccess) await expect(page.locator('.toast')).toHaveCount(0, { timeout: 10000 });
  for (const width of [1440, 390]) {
    await page.setViewportSize({ width, height: width === 390 ? 844 : 1000 });
    await page.evaluate(() => document.fonts.ready);
    await expect.poll(() => page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true);
    await page.screenshot({ path: resolve(screenshots, name + '-' + width + '.png'), fullPage: true, animations: 'disabled' });
  }
  await page.setViewportSize({ width: 1440, height: 1000 });
}
async function navigation(page: Page, label: string): Promise<void> {
  if ((page.viewportSize()?.width ?? 1440) <= 800) await page.getByRole('button', { name: 'Ouvrir le menu' }).click();
  await page.getByRole('link', { name: label, exact: true }).click();
}
async function seedLogin(page: Page): Promise<void> {
  await page.goto('/connexion');
  await page.getByLabel('Adresse e-mail', { exact: true }).fill('entrepreneur.test@entrepreneurtn.tn');
  await page.getByLabel('Mot de passe', { exact: true }).fill('Entre#2026');
  await page.getByRole('button', { name: 'Se connecter', exact: true }).click();
  await expect(page.getByRole('heading', { name: 'Accueil', exact: true })).toBeVisible();
}

test.beforeAll(async () => { await mkdir(screenshots, { recursive: true }); });
test.afterAll(async ({ request }) => {
  if (!userId) return;
  if (!/^[0-9a-f-]{36}$/i.test(userId)) throw new Error('Unexpected test user identifier');
  execFileSync('docker', ['compose', 'exec', '-T', 'roadmap-db', 'mysql', '-u', 'app', '-papp', 'roadmap_db', '-e',
    "DELETE FROM steps WHERE project_id IN (SELECT id FROM projects WHERE owner_id='" + userId + "'); DELETE FROM projects WHERE owner_id='" + userId + "';"], { cwd: repo, stdio: 'pipe' });
  execFileSync('docker', ['compose', 'exec', '-T', 'user-db', 'psql', '-U', 'app', '-d', 'user_db', '-v', 'ON_ERROR_STOP=1', '-c', "DELETE FROM user_profiles WHERE user_id='" + userId + "';"], { cwd: repo, stdio: 'pipe' });
  const admin = await request.post(KEYCLOAK + '/realms/master/protocol/openid-connect/token', { form: { grant_type: 'password', client_id: 'admin-cli', username: 'admin', password: 'admin' } });
  expect(admin.ok()).toBeTruthy();
  const token: { access_token: string } = await admin.json();
  const deleted = await request.delete(KEYCLOAK + '/admin/realms/entrepreneurtn/users/' + userId, { headers: { Authorization: 'Bearer ' + token.access_token } });
  expect(deleted.status()).toBe(204);
});

test('parcours réel inscription, projet, étapes, profil, restauration et déconnexion', async ({ page }) => {
  const browserErrors: string[] = [], foreignApiCalls: string[] = [];
  page.on('pageerror', error => browserErrors.push(error.message));
  page.on('request', request => { if (new URL(request.url()).pathname.startsWith('/api/') && new URL(request.url()).origin !== API) foreignApiCalls.push(request.url()); });
  await page.goto('/projets');
  await expect(page).toHaveURL(/connexion.*retour=/);
  await capture(page, 'connexion');
  await page.getByRole('link', { name: 'Créer un compte' }).click();
  await capture(page, 'inscription');
  await page.getByLabel('Prénom et nom').fill('Compte Démonstration');
  await page.getByLabel('Adresse e-mail', { exact: true }).fill(email);
  await page.getByLabel('Mot de passe', { exact: true }).fill(password);
  const registered = page.waitForResponse(response => response.url() === API + '/api/auth/register' && response.request().method() === 'POST');
  await page.getByRole('button', { name: 'Créer mon compte' }).click();
  const accountResponse = await registered;
  expect(accountResponse.status()).toBe(201);
  userId = (await accountResponse.json() as { id: string }).id;
  await expect(page.getByRole('heading', { name: 'Se connecter', exact: true })).toBeVisible();
  await expect(page.getByRole('status')).toContainText('Votre compte est créé');
  await page.getByLabel('Mot de passe', { exact: true }).fill(password);
  await page.getByRole('button', { name: 'Se connecter', exact: true }).click();
  await expect(page.getByRole('heading', { name: 'Mes projets', exact: true })).toBeVisible();
  await navigation(page, 'Accueil');
  await expect(page.getByRole('heading', { name: 'Votre premier projet', exact: true })).toBeVisible();
  await capture(page, 'accueil-vide');
  await page.getByRole('link', { name: 'Créer mon premier projet' }).click();
  await capture(page, 'creation-projet');
  await page.getByLabel('Nom du projet').fill('Atelier de céramique — démonstration');
  await page.getByLabel('Secteur d’activité').fill('Artisanat');
  await page.getByLabel('Région', { exact: false }).fill('Tunis');
  await page.getByRole('radio', { name: /Société/ }).check();
  const created = page.waitForResponse(response => response.url() === API + '/api/projects' && response.request().method() === 'POST');
  await page.getByRole('button', { name: 'Créer le projet', exact: true }).click();
  expect((await created).status()).toBe(201);
  await expect(page.getByRole('heading', { name: 'Votre progression', exact: true })).toBeVisible();
  const initialCount = await page.locator('select.step-status').count();
  expect(initialCount).toBeGreaterThanOrEqual(3);
  const patched = page.waitForResponse(response => /\/api\/steps\/\d+\/status$/.test(response.url()) && response.request().method() === 'PATCH');
  await page.locator('select.step-status').first().selectOption('DONE');
  expect((await patched).status()).toBe(200);
  await expect(page.locator('.progress-number')).toHaveText(Math.round(100 / initialCount) + ' %');
  await expect(page.getByText('Le bilan est indisponible pour le moment.')).toBeVisible();
  await expect(page.locator('.toast')).toHaveCount(1);
  await capture(page, 'notification-succes', true);
  await capture(page, 'feuille-de-route');

  await page.route('**/api/steps/*/status', route => route.fulfill({ status: 503, contentType: 'application/problem+json', body: JSON.stringify({ detail: 'unavailable' }) }));
  await page.locator('select.step-status').nth(1).selectOption('DONE');
  await expect(page.locator('.step-error')).toContainText('Le statut précédent a été conservé');
  await expect(page.locator('select.step-status').nth(1)).toHaveValue('TODO');
  await expect(page.locator('.progress-number')).toHaveText(Math.round(100 / initialCount) + ' %');
  await capture(page, 'etape-erreur');
  await page.unroute('**/api/steps/*/status');
  await page.getByRole('button', { name: 'Actualiser', exact: true }).click();
  await expect(page.locator('.step-error')).toHaveCount(0);
  await navigation(page, 'Projets');
  await expect(page.getByRole('link', { name: 'Atelier de céramique — démonstration', exact: true })).toBeVisible();
  await capture(page, 'projets');
  await navigation(page, 'Accueil');
  await expect(page.getByRole('heading', { name: 'Projets récents' })).toBeVisible();
  await capture(page, 'accueil');
  await page.setViewportSize({ width: 390, height: 844 });
  await page.getByRole('button', { name: 'Ouvrir le menu' }).click();
  await expect(page.getByRole('dialog', { name: 'Menu de navigation' })).toBeVisible();
  await page.screenshot({ path: resolve(screenshots, 'menu-390.png'), animations: 'disabled' });
  await page.keyboard.press('Escape');
  await expect(page.getByRole('dialog')).not.toBeVisible();
  await navigation(page, 'Profil');
  await expect(page.getByRole('heading', { name: 'Mon profil', exact: true })).toBeVisible();
  await page.getByLabel('Entreprise', { exact: true }).fill('Atelier de démonstration');
  await page.getByLabel('Téléphone', { exact: true }).fill('+216 20 123 456');
  await page.getByLabel('Région', { exact: true }).fill('Tunis');
  await page.getByLabel('À propos de votre activité').fill('Compte temporaire utilisé pour vérifier le parcours complet dans Docker.');
  const saved = page.waitForResponse(response => response.url() === API + '/api/users/me/profile' && response.request().method() === 'PUT');
  await page.getByRole('button', { name: 'Enregistrer les modifications' }).click();
  expect((await saved).status()).toBe(200);
  await expect(page.getByText('Votre profil a été enregistré.', { exact: true })).toBeVisible();
  await page.reload();
  await expect(page.getByLabel('Entreprise', { exact: true })).toHaveValue('Atelier de démonstration');
  expect(await page.evaluate(() => Object.keys(sessionStorage))).toEqual(['entrepreneurtn.refreshToken']);
  await capture(page, 'profil');
  await page.getByRole('button', { name: 'Se déconnecter', exact: true }).click();
  await expect(page.getByRole('heading', { name: 'Se connecter', exact: true })).toBeVisible();
  expect(await page.evaluate(() => sessionStorage.getItem('entrepreneurtn.refreshToken'))).toBeNull();
  await page.goBack();
  await expect(page.getByRole('heading', { name: 'Se connecter', exact: true })).toBeVisible();
  expect(foreignApiCalls).toEqual([]);
  expect(browserErrors).toEqual([]);
});

test('un refresh expiré renvoie à la connexion avec une explication', async ({ page }) => {
  await page.addInitScript(() => sessionStorage.setItem('entrepreneurtn.refreshToken', 'expired-test-refresh'));
  await page.goto('/projets');
  await expect(page.getByRole('heading', { name: 'Se connecter', exact: true })).toBeVisible();
  await expect(page.getByRole('status')).toContainText('Votre session a expiré');
  await capture(page, 'session-expiree');
});

test('une indisponibilité présente une reprise sans perte de navigation', async ({ page }) => {
  await page.route('**/api/projects', route => route.fulfill({ status: 503, contentType: 'application/problem+json', body: JSON.stringify({ detail: 'unavailable' }) }));
  await seedLogin(page);
  await expect(page.getByRole('alert')).toContainText('temporairement indisponible');
  await capture(page, 'service-indisponible');
  await page.unroute('**/api/projects');
  await page.getByRole('button', { name: 'Réessayer', exact: true }).click();
  await expect(page.getByRole('heading', { name: 'Votre premier projet', exact: true })).toBeVisible();
});

test('deux 401 du profil utilisent un seul refresh réel', async ({ page }) => {
  await seedLogin(page);
  const refused = new Set<string>();
  let refreshCount = 0;
  page.on('request', request => { if (request.url() === API + '/api/auth/refresh') refreshCount++; });
  await page.route(/http:\/\/localhost:8888\/api\/users\/me(?:\/profile)?$/, async route => {
    if (!refused.has(route.request().url())) { refused.add(route.request().url()); await route.fulfill({ status: 401, body: '' }); }
    else await route.continue();
  });
  await navigation(page, 'Profil');
  await expect(page.getByLabel('Entreprise', { exact: true })).toBeVisible();
  expect(refreshCount).toBe(1);
  expect(refused.size).toBe(2);
});
