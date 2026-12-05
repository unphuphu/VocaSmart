import { expect, test } from '@playwright/test'

import { registerNewUser } from './helpers'

test('ngữ pháp: xem thì có sẵn, đổi trạng thái học, thêm cấu trúc cá nhân', async ({ page }) => {
  await registerNewUser(page)

  await page.goto('/grammar')
  await expect(page.getByRole('heading', { level: 1, name: 'Ngữ pháp tiếng Anh' })).toBeVisible()
  await expect(page.getByRole('tab', { name: /Các thì tiếng Anh/, selected: true })).toBeVisible()

  // Mở thì Hiện tại đơn và đánh dấu Đang ôn.
  await page.getByRole('link', { name: 'Hiện tại đơn', exact: true }).click()
  await expect(page).toHaveURL(/\/grammar\/[0-9a-f-]{36}$/)
  const statusGroup = page.getByRole('group', { name: 'Cập nhật trạng thái học' })
  await expect(statusGroup.getByRole('button', { name: 'Chưa học', pressed: true })).toBeVisible()
  await statusGroup.getByRole('button', { name: 'Đang ôn' }).click()
  await expect(statusGroup.getByRole('button', { name: 'Đang ôn', pressed: true })).toBeVisible()

  // Trạng thái được lưu ở backend: tải lại vẫn giữ.
  await page.reload()
  await expect(statusGroup.getByRole('button', { name: 'Đang ôn', pressed: true })).toBeVisible()

  // Thêm cấu trúc ngữ pháp cá nhân, rồi thấy nó ở tab Các cấu trúc ngữ pháp.
  await page.goto('/grammar/new')
  await page.getByLabel('Tiêu đề').fill('Câu bị động (Passive Voice)')
  await page.getByLabel('Công thức').fill('S + be + V3/ed + (by O)')
  await page.getByLabel('Mô tả').fill('Dùng khi muốn nhấn mạnh đối tượng chịu tác động.')
  await page.getByLabel('Ví dụ', { exact: true }).fill('The house was built in 1990.\n(Ngôi nhà được xây năm 1990.)')
  await page.getByRole('button', { name: 'Lưu cấu trúc ngữ pháp' }).click()
  await expect(page.getByText('Đã lưu cấu trúc ngữ pháp!')).toBeVisible()

  await page.goto('/grammar')
  const customTab = page.getByRole('tab', { name: /Các cấu trúc ngữ pháp/ })
  await customTab.click()
  await expect(customTab).toHaveAttribute('aria-selected', 'true')
  await expect(page.getByRole('link', { name: 'Câu bị động', exact: true })).toBeVisible()
})
