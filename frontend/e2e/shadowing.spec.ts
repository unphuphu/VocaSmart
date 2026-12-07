import { expect, test } from '@playwright/test'

import { registerNewUser } from './helpers'

/**
 * Phát hành Shadowing (Task 41): backend chạy với FEATURE_SHADOWING=true (từ Task 52, Dịch và Chat cũng bật). Không ghi âm
 * (Chromium headless không có micro); chấm điểm đã có unit test ở `scoring.test.ts` và `ShadowingPage.test.tsx`.
 */
test('shadowing: mở từ Sidebar, nghe bài mẫu, đổi tốc độ, ẩn nghĩa, đổi chủ đề', async ({ page }) => {
  await registerNewUser(page)

  // Thẻ trên Tổng quan đã là liên kết, không còn "Sắp ra mắt".
  await expect(page.getByRole('link', { name: /Luyện Shadowing/ })).toBeVisible()

  const nav = page.getByRole('navigation', { name: 'Điều hướng chính' })
  await nav.getByRole('link', { name: 'Shadowing' }).click()
  await expect(page).toHaveURL(/\/shadowing/)
  await expect(page.getByRole('heading', { level: 1, name: 'Shadowing' })).toBeVisible()

  // Bài đầu tiên của chủ đề mặc định (Giao tiếp công sở) được mở sẵn, có bản chép lời và nghĩa tiếng Việt.
  const lessonHeading = page.locator('#lesson-heading')
  await expect(lessonHeading).not.toBeEmpty()
  const firstTitle = (await lessonHeading.textContent())?.trim() ?? ''
  await expect(page.getByText('Câu 1', { exact: false }).first()).toBeVisible()

  // Âm thanh mẫu là file tĩnh trên cùng origin.
  const audio = await page.request.get('/audio/shadowing/manifest.json')
  expect(audio.ok()).toBe(true)

  // Phát rồi tạm dừng; đồng hồ phải chạy (mp3 phát được, hoặc dự phòng giọng trình duyệt).
  await page.getByRole('button', { name: 'Phát bài' }).click()
  await expect(page.getByRole('button', { name: 'Tạm dừng' })).toBeVisible()
  await page.getByRole('button', { name: 'Tạm dừng' }).click()
  await expect(page.getByRole('button', { name: 'Phát bài' })).toBeVisible()

  // Đổi tốc độ.
  const speeds = page.getByRole('group', { name: 'Tốc độ phát' })
  await speeds.getByRole('button', { name: '0.75x' }).click()
  await expect(speeds.getByRole('button', { name: '0.75x', pressed: true })).toBeVisible()
  await expect(page.getByText(/Tốc độ chậm/)).toBeVisible()

  // Ẩn rồi hiện lại nghĩa tiếng Việt.
  await page.getByRole('button', { name: 'Ẩn nghĩa tiếng Việt' }).click()
  await expect(page.getByRole('button', { name: 'Hiện nghĩa tiếng Việt' })).toBeVisible()
  await page.getByRole('button', { name: 'Hiện nghĩa tiếng Việt' }).click()

  // Đổi chủ đề ⇒ mở bài khác.
  const topics = page.getByRole('group', { name: 'Chủ đề Shadowing' })
  await topics.getByRole('button', { name: 'IELTS Speaking' }).click()
  await expect(topics.getByRole('button', { name: 'IELTS Speaking', pressed: true })).toBeVisible()
  await expect(lessonHeading).not.toHaveText(firstTitle)
})

test('Dịch và Chat cũng đã bật cùng Shadowing: Sidebar bấm được, API trả 200', async ({ page }) => {
  await registerNewUser(page)

  // Sau Task 52, CI bật cả ba cờ; "tắt cờ ⇒ 404" được kiểm ở backend (`TranslationDisabledIT`, `ConversationDisabledIT`).
  const nav = page.getByRole('navigation', { name: 'Điều hướng chính' })
  await expect(nav.locator('[aria-disabled="true"]')).toHaveCount(0)
  for (const label of ['Shadowing', 'Dịch tiếng Anh', 'Chat AI']) {
    await expect(nav.getByRole('link', { name: label })).toBeVisible()
  }

  await page.goto('/translate')
  await expect(page.getByRole('heading', { level: 1, name: 'Dịch tiếng Anh' })).toBeVisible()

  // Gọi bằng phiên đăng nhập của trang: Shadowing và Chat trả dữ liệu thật.
  const lessons = await page.request.get('/api/v1/shadowing/lessons')
  expect(lessons.status()).toBe(200)
  const body = (await lessons.json()) as { items: unknown[] }
  expect(body.items).toHaveLength(9)
  const chat = await page.request.get('/api/v1/chat/suggested-topics')
  expect(chat.status()).toBe(200)
})
