import { readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'

import AxeBuilder from '@axe-core/playwright'
import { expect, test, type Page } from '@playwright/test'

import { registerNewUser, reviewStage } from './helpers'

/** File Mistral xuất thật cho Buổi 20 (định dạng mới, có khung ```json), dùng chung với test backend. */
const SESSION20 = readFileSync(
  fileURLToPath(new URL('../../backend/src/test/resources/import/mistral-session20-v3-topics.json', import.meta.url)),
  'utf8',
)

/** Không có vi phạm axe mức serious/critical (WCAG 2.2 AA, kiến trúc mục 9.4). */
async function expectAccessible(page: Page, screen: string) {
  await expect(page.locator('[aria-busy="true"]')).toHaveCount(0)
  const results = await new AxeBuilder({ page })
    .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'])
    .analyze()
  const blocking = results.violations.filter((v) => v.impact === 'serious' || v.impact === 'critical')
  expect(blocking.map((v) => `[${screen}] ${v.id}: ${v.nodes.map((n) => n.target.join(' ')).join(', ')}`)).toEqual([])
}

test('nhập Buổi 20 từ JSON, xem lại buổi học và ôn từ của buổi bằng Flashcard', async ({ page }) => {
  test.setTimeout(120_000)
  await registerNewUser(page)

  await page.goto('/import')
  await page.getByLabel('Dán JSON').fill(SESSION20)
  await page.getByRole('button', { name: 'Kiểm tra' }).click()

  const preview = page.getByRole('region', { name: 'Xem trước' })
  await expect(preview.getByRole('table', { name: 'Từ vựng chủ đề Máy tính & Internet' })).toBeVisible()
  await expect(preview.getByRole('table', { name: 'Từ vựng chủ đề Bưu điện & gửi hàng' })).toBeVisible()
  await expect(preview.getByText('Tiêu đề quá dài.')).toBeVisible()
  await expectAccessible(page, 'Nhập bài học')
  await page.getByRole('button', { name: 'Nhập 46 mục' }).click()

  await expect(page).toHaveURL(/\/lessons\/20$/)
  await expect(page.getByRole('heading', { level: 2, name: 'Máy tính & Internet · Bưu điện & gửi hàng' })).toBeVisible()
  await expect(page.getByRole('region', { name: 'Từ vựng chủ đề Máy tính & Internet' }).getByText('computer', { exact: true })).toBeVisible()
  await expect(page.getByRole('region', { name: 'Bài học chi tiết' })).toBeVisible()
  await expectAccessible(page, 'Chi tiết buổi học')

  await page.goto('/lessons')
  await expect(page.getByRole('region', { name: 'Đang học: Buổi 20 / 90' })).toBeVisible()
  await expectAccessible(page, 'Bài học')
  await page.getByRole('link', { name: 'Xem lại Buổi 20' }).click()

  await page.getByRole('button', { name: 'Ôn bằng Flashcard' }).click()
  await expect(page).toHaveURL(/\/review$/)
  await expect(reviewStage(page).getByText('1 / 45')).toBeVisible()
})
