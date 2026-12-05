import { expect, test } from '@playwright/test'

import { addWords, createCategory, currentTerm, meaningOf, registerNewUser, reviewStage } from './helpers'

const WORDS = [
  { term: 'happy', meaning: 'vui vẻ', example: 'She looks happy today.' },
  { term: 'tired', meaning: 'mệt mỏi', example: 'I am tired after work.' },
]

test('flashcard: lật thẻ xem nghĩa, tự chấm và xem tổng hợp', async ({ page }) => {
  await registerNewUser(page)
  const categoryId = await createCategory(page, 'Cảm xúc')
  await addWords(page, categoryId, WORDS)

  await page.goto('/review?mode=flashcard')
  await expect(page.getByRole('button', { name: 'Flashcard', pressed: true })).toBeVisible()
  await expect(page.getByText('Phiên này có 2 thẻ.', { exact: false })).toBeVisible()
  await page.getByRole('button', { name: 'Bắt đầu' }).click()

  const stage = reviewStage(page)
  const ratings = page.getByRole('group', { name: 'Tự chấm mức độ nhớ' })

  // Thẻ 1: lật xem nghĩa và câu ví dụ, chấm "Đã thuộc".
  await expect(stage.getByText('1 / 2')).toBeVisible()
  const first = await currentTerm(page)
  const firstWord = meaningOf(WORDS, first)
  const flip = page.getByRole('button', { name: 'Lật thẻ xem nghĩa' })
  await expect(flip).toBeFocused()
  await flip.click()
  await expect(stage.getByText(firstWord.meaning)).toBeVisible()
  await expect(stage.getByText(firstWord.example ?? '')).toBeVisible()
  await expect(page.getByRole('button', { name: 'Xem lại mặt trước', pressed: true })).toBeVisible()
  await ratings.getByRole('button', { name: 'Đã thuộc' }).click()

  // Thẻ 2: nút lật có focus sẵn, lật bằng bàn phím rồi chấm "Chưa nhớ".
  await expect(stage.getByText('2 / 2')).toBeVisible()
  const second = await currentTerm(page)
  expect(second).not.toBe(first)
  await expect(page.getByRole('button', { name: 'Lật thẻ xem nghĩa' })).toBeFocused()
  await page.keyboard.press('Enter')
  await expect(stage.getByText(meaningOf(WORDS, second).meaning)).toBeVisible()
  await ratings.getByRole('button', { name: 'Chưa nhớ' }).click()

  await expect(page).toHaveURL(/\/review\/sessions\/[0-9a-f-]{36}\/summary$/)
  await expect(page.getByRole('heading', { level: 1, name: 'Tổng hợp kết quả kiểm tra' })).toBeVisible()
  await expect(page.getByText('Chế độ: Phiên Flashcard hôm nay', { exact: false })).toBeVisible()
  const table = page.getByRole('table')
  await expect(table.getByRole('row', { name: new RegExp(first) })).toContainText('Đã thuộc')
  await expect(table.getByRole('row', { name: new RegExp(second) })).toContainText('Chưa nhớ')
})
