import { expect, test } from '@playwright/test';
import { iniciarSesion } from './helpers';

test.describe('bandeja de alertas', () => {
	test('admin carga la bandeja de alertas', async ({ page }) => {
		await iniciarSesion(page, 'admin1');
		await page.getByRole('link', { name: 'Alertas' }).click();

		await expect(page.getByRole('heading', { name: 'Bandeja de alertas' })).toBeVisible();
		await expect(page.locator('table tbody tr').first()).toBeVisible();
	});
});
