import { expect, type Page } from '@playwright/test'

/** Tên đăng nhập ngẫu nhiên để mỗi kịch bản dùng một người dùng mới (3–30 ký tự a-z0-9._). */
export function randomUsername(): string {
  return `e2e_${Date.now().toString(36)}${Math.random().toString(36).slice(2, 8)}`
}

/** Đăng ký người dùng mới qua giao diện và chờ vào màn Tổng quan. */
export async function registerNewUser(page: Page): Promise<string> {
  const username = randomUsername()
  await page.goto('/register')
  await page.getByLabel('Họ và tên').fill('Người dùng E2E')
  await page.getByLabel('Tên đăng nhập').fill(username)
  await page.getByLabel('Mật khẩu', { exact: true }).fill('matkhau-e2e-123')
  const invite = page.getByLabel('Mã mời')
  if (await invite.isVisible()) {
    await invite.fill(process.env.E2E_INVITE_CODE ?? '')
  }
  await page.getByRole('button', { name: 'Đăng ký tài khoản' }).click()
  // Băm mật khẩu argon2id tốn CPU, nhiều worker đăng ký cùng lúc có thể chậm.
  await expect(page).toHaveURL(/\/$/, { timeout: 30_000 })
  return username
}

/** Tạo danh mục qua hộp thoại Tạo danh mục (`/categories/new`); trả về id lấy từ URL chi tiết. */
export async function createCategory(page: Page, name: string): Promise<string> {
  await page.goto('/categories/new')
  const dialog = page.getByRole('dialog', { name: 'Tạo danh mục mới' })
  await dialog.getByLabel('Tên danh mục').fill(name)
  await dialog.getByRole('button', { name: 'Tạo danh mục', exact: true }).click()
  await expect(page).toHaveURL(/\/categories\/[0-9a-f-]{36}$/)
  return page.url().split('/').pop() ?? ''
}

export interface WordInput {
  term: string
  meaning: string
  example?: string
}

/** Thêm từ vào danh mục qua màn Thêm từ mới (form giữ nguyên trang sau mỗi lần lưu). */
export async function addWords(page: Page, categoryId: string, words: WordInput[]): Promise<void> {
  await page.goto(`/words/new?categoryId=${categoryId}`)
  for (const word of words) {
    await page.getByLabel('Từ tiếng Anh', { exact: true }).fill(word.term)
    await page.getByLabel('Nghĩa tiếng Việt', { exact: true }).fill(word.meaning)
    if (word.example) await page.getByLabel('Câu ví dụ (không bắt buộc)', { exact: true }).fill(word.example)
    await page.getByRole('button', { name: 'Lưu vào danh mục' }).click()
    // Lưu xong form được làm trống, sẵn sàng cho từ tiếp theo.
    await expect(page.getByLabel('Từ tiếng Anh', { exact: true })).toHaveValue('')
  }
}

/** Vùng làm bài của màn Kiểm tra (thẻ có tiêu đề "Kiểm tra từ mới theo …" hoặc "Phiên Flashcard hôm nay"). */
export function reviewStage(page: Page) {
  return page.locator('section[aria-labelledby="stage-heading"]')
}

/** Từ tiếng Anh đang hiển thị trên thẻ. */
export async function currentTerm(page: Page): Promise<string> {
  const term = reviewStage(page).locator('p[lang="en"]').first()
  await expect(term).toBeVisible()
  return (await term.textContent())?.trim() ?? ''
}

/** Nghĩa của từ trong danh sách, ném lỗi nếu thẻ hiện từ lạ. */
export function meaningOf(words: WordInput[], term: string): WordInput {
  const word = words.find((w) => w.term === term)
  if (!word) throw new Error(`Từ không có trong dữ liệu test: ${term}`)
  return word
}
