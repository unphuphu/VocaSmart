import { expect, test, type Locator, type Page } from '@playwright/test'

import { addWords, createCategory, registerNewUser } from './helpers'

/** Nhấn Tab cho tới khi `target` nhận focus (tối đa `max` lần). Chỉ dùng bàn phím, không click. */
async function tabTo(page: Page, target: Locator, max = 40): Promise<void> {
  for (let i = 0; i < max; i++) {
    if (await target.evaluate((el) => el === document.activeElement).catch(() => false)) return
    await page.keyboard.press('Tab')
  }
  await expect(target).toBeFocused()
}

/** Phần tử đang focus nằm trong `container`. */
async function expectFocusInside(container: Locator): Promise<void> {
  expect(await container.evaluate((el) => el.contains(document.activeElement))).toBe(true)
}

/**
 * PRD AC 10, kiến trúc 9.4 (Task 34): dùng các luồng chính chỉ bằng bàn phím. Liên kết bỏ qua Sidebar, hộp thoại giữ
 * focus, `Esc` đóng và trả focus về nút đã mở, combobox tìm kiếm, làm phiên kiểm tra và mở thẻ ngữ pháp bằng Space.
 */
test('dùng các luồng chính chỉ bằng bàn phím', async ({ page }) => {
  test.setTimeout(120_000)
  await registerNewUser(page)
  const categoryId = await createCategory(page, 'Công việc')
  await addWords(page, categoryId, [
    { term: 'deadline', meaning: 'hạn chót' },
    { term: 'meeting', meaning: 'cuộc họp' },
  ])

  // Liên kết bỏ qua Sidebar là điểm Tab đầu tiên.
  await page.goto('/')
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible()
  await page.keyboard.press('Tab')
  const skip = page.getByRole('link', { name: 'Bỏ qua, đến nội dung chính' })
  await expect(skip).toBeFocused()
  await expect(skip).toBeInViewport()
  await page.keyboard.press('Enter')
  await expect(page.getByRole('main')).toBeFocused()
  await page.keyboard.press('Tab')
  await expectFocusInside(page.getByRole('main'))

  // Thêm từ mới: nút ở Topbar mở trang Thêm từ mới theo danh mục, thêm từ chỉ bằng bàn phím.
  const addWord = page.getByRole('link', { name: 'Thêm từ mới' }).first()
  await tabTo(page, addWord)
  await page.keyboard.press('Enter')
  await expect(page).toHaveURL(/\/words\/new$/)
  const term = page.getByLabel('Từ tiếng Anh', { exact: true })
  await tabTo(page, term)
  await page.keyboard.type('schedule')
  await tabTo(page, page.getByLabel('Nghĩa tiếng Việt', { exact: true }))
  await page.keyboard.type('lịch trình')
  await page.keyboard.press('Enter')
  await expect(term).toHaveValue('')
  await expect(term).toBeFocused()

  // Hộp thoại Tạo danh mục (cùng giao diện với Sửa): focus nằm trong hộp thoại, Esc đóng và trả focus về nút mở.
  await page.goto('/categories')
  const create = page.getByRole('button', { name: 'Tạo danh mục mới' })
  await tabTo(page, create)
  await page.keyboard.press('Enter')
  const dialog = page.getByRole('dialog', { name: 'Tạo danh mục mới' })
  await expect(dialog.getByLabel('Mô tả ngắn (không bắt buộc)')).toBeVisible()
  for (let i = 0; i < 8; i++) {
    await page.keyboard.press('Tab')
    await expectFocusInside(dialog)
  }
  await page.keyboard.press('Escape')
  await expect(dialog).toHaveCount(0)
  await expect(create).toBeFocused()
  await page.goto('/')
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible()

  // Tìm kiếm toàn cục: mũi tên chọn gợi ý, Esc đóng danh sách, Enter mở danh mục chứa từ.
  const search = page.getByRole('combobox', { name: 'Tìm từ vựng, thì hoặc cấu trúc' })
  await tabTo(page, search)
  await page.keyboard.type('dead')
  await expect(page.getByRole('option', { name: /deadline/ })).toBeVisible()
  await page.keyboard.press('Escape')
  await expect(search).toHaveAttribute('aria-expanded', 'false')
  await page.keyboard.press('ArrowDown')
  await expect(page.getByRole('option', { name: /deadline/ })).toHaveAttribute('aria-selected', 'true')
  await page.keyboard.press('Enter')
  await expect(page).toHaveURL(new RegExp(`/categories/${categoryId}\\?q=deadline$`))

  // Hộp thoại Sửa và Xóa danh mục: Esc trả focus về đúng nút đã mở; focus không thoát khỏi hộp thoại xóa.
  await page.goto(`/categories/${categoryId}`)
  const edit = page.getByRole('button', { name: 'Sửa danh mục Công việc' })
  await tabTo(page, edit)
  await page.keyboard.press('Enter')
  await expect(page.getByRole('dialog', { name: 'Sửa danh mục' })).toBeVisible()
  await page.keyboard.press('Escape')
  await expect(page.getByRole('dialog')).toHaveCount(0)
  await expect(edit).toBeFocused()

  const remove = page.getByRole('button', { name: 'Xóa danh mục Công việc' })
  await tabTo(page, remove)
  await page.keyboard.press('Enter')
  const confirm = page.getByRole('dialog', { name: 'Xóa danh mục?' })
  await expect(confirm.getByRole('button', { name: 'Hủy' })).toBeFocused()
  for (let i = 0; i < 4; i++) {
    await page.keyboard.press('Tab')
    await expectFocusInside(confirm)
  }
  await page.keyboard.press('Escape')
  await expect(confirm).toHaveCount(0)
  await expect(remove).toBeFocused()

  // Làm trọn một phiên kiểm tra bằng bàn phím: gõ nghĩa + Enter, Enter sang từ tiếp theo.
  await page.goto('/review?mode=daily')
  await tabTo(page, page.getByRole('button', { name: 'Bắt đầu' }))
  await page.keyboard.press('Enter')
  const answer = page.getByLabel('Điền nghĩa tiếng Việt')
  const summary = page.getByRole('heading', { level: 1, name: 'Tổng hợp kết quả kiểm tra' })
  for (let i = 0; i < 3; i++) {
    await expect(answer).toBeFocused()
    await page.keyboard.type('không biết')
    await page.keyboard.press('Enter')
    await expect(page.getByRole('button', { name: 'Từ tiếp theo' })).toBeFocused()
    await page.keyboard.press('Enter')
  }
  await expect(summary).toBeVisible()

  // Thẻ ngữ pháp mở bằng Space (kiến trúc 9.4), nút trạng thái học bấm bằng Enter.
  await page.goto('/grammar')
  const card = page.getByRole('link', { name: 'Hiện tại đơn', exact: true })
  await tabTo(page, card)
  await page.keyboard.press('Space')
  await expect(page).toHaveURL(/\/grammar\/[0-9a-f-]{36}$/)
  const reviewing = page.getByRole('group', { name: 'Cập nhật trạng thái học' }).getByRole('button', { name: 'Đang ôn' })
  await tabTo(page, reviewing)
  await page.keyboard.press('Enter')
  await expect(reviewing).toHaveAttribute('aria-pressed', 'true')
})
