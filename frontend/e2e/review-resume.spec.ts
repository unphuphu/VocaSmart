import { expect, test } from '@playwright/test'

import { addWords, createCategory, currentTerm, meaningOf, registerNewUser, reviewStage } from './helpers'

const WORDS = [
  { term: 'river', meaning: 'dòng sông' },
  { term: 'mountain', meaning: 'ngọn núi' },
  { term: 'forest', meaning: 'khu rừng' },
]

test('tải lại trang giữa phiên vẫn tiếp tục đúng câu đang làm', async ({ page }) => {
  await registerNewUser(page)
  const categoryId = await createCategory(page, 'Thiên nhiên')
  await addWords(page, categoryId, WORDS)

  await page.goto('/review?mode=daily')
  await page.getByRole('button', { name: 'Bắt đầu' }).click()
  const stage = reviewStage(page)
  await expect(stage.getByText('1 / 3')).toBeVisible()

  const answered = await currentTerm(page)
  await page.getByLabel('Điền nghĩa tiếng Việt').fill(meaningOf(WORDS, answered).meaning)
  await page.getByRole('button', { name: 'Kiểm tra' }).click()
  await expect(stage.getByRole('status')).toContainText('Chính xác')

  // Tải lại ngay lúc đang hiện phản hồi: phiên dở được đọc lại từ backend và tiếp tục ở câu thứ hai.
  await page.reload()
  await expect(stage.getByText('2 / 3')).toBeVisible()
  const resumed = await currentTerm(page)
  expect(resumed).not.toBe(answered)
  await expect(page.getByLabel('Điền nghĩa tiếng Việt')).toHaveValue('')
  await expect(page.getByRole('complementary', { name: 'Kết quả phiên học' })).toContainText('100% đúng')

  // Mở lại /review không kèm chế độ cũng tiếp tục phiên dở.
  await page.goto('/review')
  await expect(stage.getByText('2 / 3')).toBeVisible()
  expect(await currentTerm(page)).toBe(resumed)

  for (const position of [2, 3]) {
    await expect(stage.getByText(`${position} / 3`)).toBeVisible()
    const term = await currentTerm(page)
    await page.getByLabel('Điền nghĩa tiếng Việt').fill(meaningOf(WORDS, term).meaning)
    await page.getByRole('button', { name: 'Kiểm tra' }).click()
    await expect(stage.getByRole('status')).toContainText('Chính xác')
    await page.getByRole('button', { name: 'Từ tiếp theo' }).click()
  }

  await expect(page.getByRole('heading', { level: 1, name: 'Tổng hợp kết quả kiểm tra' })).toBeVisible()
  await expect(page.getByText('100% đúng')).toBeVisible()
})
