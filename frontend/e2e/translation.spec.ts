import { expect, test } from '@playwright/test'

import { createCategory, registerNewUser } from './helpers'

/**
 * Phát hành Dịch (Task 52): backend chạy profile dev với FEATURE_TRANSLATION=true và nhà cung cấp `fake`
 * (FakeAiGateway trả cố định: "This is a sample translation." / "Đây là bản dịch mẫu." kèm từ nổi bật "sample" = "mẫu",
 * không phụ thuộc văn bản nhập), nên không cần key thật.
 */
test.describe('Dịch', () => {
  test('mở từ Tổng quan và Sidebar, dịch hai chiều, đếm ký tự, lưu từ nổi bật vào danh mục', async ({ page, context }) => {
    await context.grantPermissions(['clipboard-read', 'clipboard-write'])
    await registerNewUser(page)

    // Thẻ Dịch trên Tổng quan đã là liên kết, không còn "Sắp ra mắt".
    const card = page.getByRole('link', { name: /Dịch tiếng Anh/ }).first()
    await expect(card).toBeVisible()
    const nav = page.getByRole('navigation', { name: 'Điều hướng chính' })
    await expect(nav.locator('[aria-disabled="true"]', { hasText: 'Dịch tiếng Anh' })).toHaveCount(0)
    await nav.getByRole('link', { name: 'Dịch tiếng Anh' }).click()
    await expect(page).toHaveURL(/\/translate$/)
    await expect(page.getByRole('heading', { level: 1, name: 'Dịch tiếng Anh' })).toBeVisible()

    // Trạng thái trống và nút Dịch bị khóa khi chưa nhập.
    await expect(page.getByText('Nhập văn bản bên trái và nhấn "Dịch ngay" để xem kết quả.')).toBeVisible()
    const translate = page.getByRole('button', { name: 'Dịch ngay' })
    await expect(translate).toBeDisabled()

    // Đếm ký tự.
    const source = page.getByPlaceholder('Nhập từ, câu hoặc đoạn văn cần dịch...')
    await source.fill('We need to streamline the process.')
    await expect(page.getByText('34 / 500')).toBeVisible()

    // Dịch Anh -> Việt.
    await translate.click()
    await expect(page.getByText('Đây là bản dịch mẫu.')).toBeVisible()
    await expect(page.getByTestId('remaining')).toHaveText('Hôm nay còn 99 lượt dịch')
    await expect(page.getByText('Từ vựng nổi bật trong câu')).toBeVisible()
    await expect(page.getByText('mẫu', { exact: false }).first()).toBeVisible()

    // Sao chép (Chromium headless có clipboard khi được cấp quyền).
    await page.getByRole('button', { name: 'Sao chép' }).click()
    await expect(page.getByRole('button', { name: 'Đã sao chép' })).toBeVisible()
    expect(await page.evaluate(() => navigator.clipboard.readText())).toBe('Đây là bản dịch mẫu.')
    await expect(page.getByRole('button', { name: 'Sao chép' })).toBeVisible()

    // Đảo chiều: kết quả cũ bị xóa, dịch Việt -> Anh, số lượt giảm tiếp.
    await page.getByRole('button', { name: 'Đảo chiều ngôn ngữ' }).click()
    await expect(page.getByLabel('Văn bản gốc (Tiếng Việt)')).toBeVisible()
    await expect(page.getByRole('heading', { name: 'Bản dịch (Tiếng Anh)' })).toBeVisible()
    // Bản dịch cũ thành văn bản gốc mới, kết quả cũ bị xóa.
    await expect(page.getByLabel('Văn bản gốc (Tiếng Việt)')).toHaveValue('Đây là bản dịch mẫu.')
    await expect(page.getByTestId('remaining')).toHaveCount(0)
    await page.getByPlaceholder('Nhập từ, câu hoặc đoạn văn cần dịch...').fill('Chúng ta cần tinh gọn quy trình.')
    await page.getByRole('button', { name: 'Dịch ngay' }).click()
    await expect(page.getByText('This is a sample translation.')).toBeVisible()
    await expect(page.getByTestId('remaining')).toHaveText('Hôm nay còn 98 lượt dịch')
    // `term` luôn là tiếng Anh ở chiều Việt -> Anh.
    await expect(page.getByLabel('Lưu vào danh mục: sample')).toBeVisible()

    // Chưa có danh mục: hộp thoại gợi ý tạo danh mục; sau khi tạo thì lưu được từ nổi bật.
    await page.getByLabel('Lưu vào danh mục: sample').click()
    const dialog = page.getByRole('dialog', { name: 'Thêm từ mới theo danh mục' })
    await expect(dialog).toBeVisible()
    await page.keyboard.press('Escape')
    await expect(dialog).toHaveCount(0)

    await createCategory(page, 'Từ vựng khi dịch')
    await page.goto('/translate')
    await page.getByPlaceholder('Nhập từ, câu hoặc đoạn văn cần dịch...').fill('A sample sentence')
    await page.getByRole('button', { name: 'Dịch ngay' }).click()
    await expect(page.getByText('Đây là bản dịch mẫu.')).toBeVisible()
    await page.getByLabel('Lưu vào danh mục: sample').click()
    await expect(dialog.getByLabel('Từ tiếng Anh')).toHaveValue('sample')
    await expect(dialog.getByLabel('Nghĩa tiếng Việt')).toHaveValue('mẫu')
    await dialog.getByRole('button', { name: 'Lưu từ mới' }).click()
    await expect(dialog).toHaveCount(0)

    // Từ đã vào danh mục (dữ liệu thật của backend).
    const words = await page.request.get('/api/v1/words/recent')
    expect(words.ok()).toBe(true)
    expect(JSON.stringify(await words.json())).toContain('"term":"sample"')
  })

  test('chặn quá 500 ký tự và xóa văn bản', async ({ page }) => {
    await registerNewUser(page)
    await page.goto('/translate')
    const source = page.getByPlaceholder('Nhập từ, câu hoặc đoạn văn cần dịch...')
    await source.fill('a'.repeat(600))
    await expect(page.getByText('500 / 500')).toBeVisible()
    await page.getByRole('button', { name: 'Xóa văn bản' }).click()
    await expect(source).toHaveValue('')
    await expect(page.getByText('0 / 500')).toBeVisible()
  })
})
