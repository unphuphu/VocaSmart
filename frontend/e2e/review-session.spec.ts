import { expect, test } from '@playwright/test'

import { addWords, createCategory, currentTerm, meaningOf, registerNewUser, reviewStage } from './helpers'

const WORDS = [
  { term: 'apple', meaning: 'quả táo' },
  { term: 'book', meaning: 'quyển sách' },
]

test('đăng ký → tạo danh mục → thêm từ → làm phiên kiểm tra → màn tổng hợp', async ({ page }) => {
  await registerNewUser(page)

  const categoryId = await createCategory(page, 'Trái cây và đồ vật')
  await expect(page.getByRole('heading', { name: 'Trái cây và đồ vật' })).toBeVisible()
  await addWords(page, categoryId, WORDS)

  await page.goto('/review?mode=daily')
  await expect(page.getByLabel('Phạm vi:')).toHaveValue(/^LEARNED_TODAY:/)
  await expect(page.getByText('Phiên này có 2 từ.', { exact: false })).toBeVisible()
  await page.getByRole('button', { name: 'Bắt đầu' }).click()

  const stage = reviewStage(page)
  await expect(stage.getByText('1 / 2')).toBeVisible()

  // Từ đầu tiên: trả lời đúng.
  const first = await currentTerm(page)
  await page.getByLabel('Điền nghĩa tiếng Việt').fill(meaningOf(WORDS, first).meaning)
  await page.getByRole('button', { name: 'Kiểm tra' }).click()
  await expect(stage.getByRole('status')).toContainText('Chính xác')
  await page.getByRole('button', { name: 'Từ tiếp theo' }).click()

  // Từ thứ hai: bấm Không biết, tính là sai.
  await expect(stage.getByText('2 / 2')).toBeVisible()
  const second = await currentTerm(page)
  expect(second).not.toBe(first)
  await page.getByRole('button', { name: 'Không biết' }).click()
  await expect(stage.getByRole('status')).toContainText(
    `Sai rồi! Nghĩa của từ là: ${meaningOf(WORDS, second).meaning}`,
  )
  await page.getByRole('button', { name: 'Từ tiếp theo' }).click()

  await expect(page).toHaveURL(/\/review\/sessions\/[0-9a-f-]{36}\/summary$/)
  await expect(page.getByRole('heading', { level: 1, name: 'Tổng hợp kết quả kiểm tra' })).toBeVisible()
  const table = page.getByRole('table')
  await expect(table.getByRole('row', { name: new RegExp(first) })).toContainText('Đúng')
  await expect(table.getByRole('row', { name: new RegExp(second) })).toContainText('Sai')
  await expect(page.getByText('50% đúng')).toBeVisible()
})
