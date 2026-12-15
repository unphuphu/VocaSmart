import AxeBuilder from '@axe-core/playwright'
import { expect, test, type Page, type TestInfo } from '@playwright/test'

import { addWords, createCategory, registerNewUser, reviewStage } from './helpers'

/** Chuẩn kiểm tra: WCAG 2.0/2.1/2.2 mức A và AA (PRD, kiến trúc mục 9.4). */
const WCAG_TAGS = ['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa']
const BLOCKING = new Set(['serious', 'critical'])

interface Finding {
  screen: string
  id: string
  impact: string
  help: string
  targets: string[]
}

/**
 * Quét axe một màn hình và gom mọi vi phạm để báo cáo đủ một lượt thay vì dừng ở màn đầu tiên. Chỉ serious/critical
 * làm test đỏ; mức moderate/minor được đính kèm báo cáo để rà soát ở Task 34.
 */
async function scan(page: Page, screen: string, findings: Finding[]): Promise<void> {
  // Chờ hết skeleton/trạng thái tải để quét nội dung thật.
  await expect(page.locator('[aria-busy="true"]')).toHaveCount(0)
  const results = await new AxeBuilder({ page }).withTags(WCAG_TAGS).analyze()
  for (const violation of results.violations) {
    findings.push({
      screen,
      id: violation.id,
      impact: violation.impact ?? 'unknown',
      help: violation.help,
      targets: violation.nodes.map((node) => node.target.join(' ')),
    })
  }
}

async function report(all: Finding[], testInfo: TestInfo): Promise<void> {
  await testInfo.attach('axe-violations.json', { body: JSON.stringify(all, null, 2), contentType: 'application/json' })
  const minor = all.filter((f) => !BLOCKING.has(f.impact))
  if (minor.length > 0) {
    const lines = minor.map((f) => `  [${f.screen}] ${f.impact} ${f.id}: ${f.targets.join(', ')}`)
    console.log(`axe (không chặn) ${testInfo.title}:\n${lines.join('\n')}`)
  }
  const findings = all.filter((f) => BLOCKING.has(f.impact))
  const summary = findings.map((f) => `[${f.screen}] ${f.impact} ${f.id}: ${f.help}\n    ${f.targets.join('\n    ')}`)
  expect(findings, `Vi phạm axe mức serious/critical:\n${summary.join('\n')}`).toEqual([])
}

test('không có vi phạm axe mức serious/critical ở các màn chính', async ({ page }, testInfo) => {
  test.setTimeout(300_000)
  const findings: Finding[] = []

  await page.goto('/login')
  await expect(page.getByRole('heading', { level: 1, name: 'Đăng nhập' })).toBeVisible()
  await scan(page, 'Đăng nhập', findings)

  await page.goto('/register')
  await expect(page.getByRole('button', { name: 'Đăng ký tài khoản' })).toBeVisible()
  await scan(page, 'Đăng ký', findings)

  await registerNewUser(page)
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible()
  await scan(page, 'Tổng quan (người mới)', findings)

  await page.goto('/categories')
  await expect(page.getByRole('heading', { level: 1, name: 'Quản lý danh mục từ mới' })).toBeVisible()
  await scan(page, 'Danh mục (trống)', findings)

  await page.goto('/categories/new')
  await expect(page.getByRole('dialog', { name: 'Tạo danh mục mới' }).getByLabel('Tên danh mục')).toBeVisible()
  await scan(page, 'Hộp thoại Tạo danh mục', findings)

  const categoryId = await createCategory(page, 'Công việc')
  await addWords(page, categoryId, [
    { term: 'deadline', meaning: 'hạn chót', example: 'The deadline is next Monday.' },
    { term: 'meeting', meaning: 'cuộc họp' },
  ])
  await scan(page, 'Thêm từ mới', findings)

  await page.goto(`/categories/${categoryId}`)
  await expect(page.getByRole('heading', { name: 'Công việc' })).toBeVisible()
  await expect(page.getByText('deadline').first()).toBeVisible()
  await scan(page, 'Chi tiết danh mục', findings)

  // Các lớp phủ (Task 34): hộp thoại xác nhận xóa, hộp thoại Sửa danh mục, ô tìm kiếm toàn cục đang mở.
  await page.getByRole('button', { name: 'Xóa danh mục Công việc' }).click()
  await expect(page.getByRole('dialog', { name: 'Xóa danh mục?' })).toBeVisible()
  await scan(page, 'Hộp thoại xác nhận xóa', findings)
  await page.keyboard.press('Escape')
  await expect(page.getByRole('dialog')).toHaveCount(0)

  await page.getByRole('button', { name: 'Sửa danh mục Công việc' }).click()
  await expect(page.getByRole('dialog', { name: 'Sửa danh mục' })).toBeVisible()
  await scan(page, 'Hộp thoại Sửa danh mục', findings)
  await page.keyboard.press('Escape')
  await expect(page.getByRole('dialog')).toHaveCount(0)

  await page.goto('/')
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible()
  await scan(page, 'Tổng quan (có dữ liệu)', findings)

  const search = page.getByRole('combobox', { name: 'Tìm từ vựng, thì hoặc cấu trúc' })
  await search.fill('dead')
  await expect(page.getByRole('option', { name: /deadline/ })).toBeVisible()
  await scan(page, 'Tìm kiếm toàn cục (đang mở)', findings)
  await search.press('Escape')
  await expect(search).toHaveAttribute('aria-expanded', 'false')

  await page.goto('/review?mode=daily')
  await expect(page.getByRole('button', { name: 'Bắt đầu' })).toBeVisible()
  await scan(page, 'Kiểm tra: chọn phạm vi', findings)

  await page.getByRole('button', { name: 'Bắt đầu' }).click()
  await expect(page.getByLabel('Điền nghĩa tiếng Việt')).toBeVisible()
  await scan(page, 'Kiểm tra: đang làm', findings)

  await page.getByRole('button', { name: 'Không biết' }).click()
  await expect(reviewStage(page).getByRole('status')).toContainText('Sai rồi!')
  await scan(page, 'Kiểm tra: phản hồi sai', findings)
  await page.getByRole('button', { name: 'Từ tiếp theo' }).click()
  await page.getByRole('button', { name: 'Không biết' }).click()
  await page.getByRole('button', { name: 'Từ tiếp theo' }).click()
  await expect(page.getByRole('heading', { level: 1, name: 'Tổng hợp kết quả kiểm tra' })).toBeVisible()
  await scan(page, 'Tổng hợp kết quả', findings)

  await page.goto('/review?mode=flashcard')
  await page.getByRole('button', { name: 'Bắt đầu' }).click()
  await page.getByRole('button', { name: 'Lật thẻ xem nghĩa' }).click()
  await expect(page.getByRole('button', { name: 'Xem lại mặt trước' })).toBeVisible()
  // Chờ hết hoạt ảnh lật thẻ: quét giữa chừng (độ mờ đang đổi) cho tỉ lệ tương phản sai.
  await page.getByTestId('flashcard-face').evaluate((el) => Promise.all(el.getAnimations().map((a) => a.finished)))
  await scan(page, 'Flashcard (mặt sau)', findings)

  await page.goto('/grammar')
  await expect(page.getByRole('link', { name: 'Hiện tại đơn', exact: true })).toBeVisible()
  await scan(page, 'Ngữ pháp: danh sách', findings)

  await page.getByRole('link', { name: 'Hiện tại đơn', exact: true }).click()
  await expect(page.getByRole('group', { name: 'Cập nhật trạng thái học' })).toBeVisible()
  await scan(page, 'Ngữ pháp: chi tiết', findings)

  await page.goto('/grammar/new')
  await expect(page.getByLabel('Tiêu đề')).toBeVisible()
  await scan(page, 'Ngữ pháp: thêm cấu trúc', findings)

  await page.goto('/settings')
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible()
  await scan(page, 'Cài đặt', findings)

  // Shadowing (Task 41): CI chạy backend với FEATURE_SHADOWING=true.
  await page.goto('/shadowing')
  await expect(page.locator('#lesson-heading')).not.toBeEmpty()
  await scan(page, 'Shadowing', findings)

  // Dịch và Chat (Task 52): CI chạy backend với FEATURE_TRANSLATION/FEATURE_CHAT=true và nhà cung cấp `fake`.
  await page.goto('/translate')
  await expect(page.getByRole('heading', { level: 1, name: 'Dịch tiếng Anh' })).toBeVisible()
  await scan(page, 'Dịch: trống', findings)
  await page.getByPlaceholder('Nhập từ, câu hoặc đoạn văn cần dịch...').fill('We need to streamline the process.')
  await page.getByRole('button', { name: 'Dịch ngay' }).click()
  await expect(page.getByText('Đây là bản dịch mẫu.')).toBeVisible()
  await scan(page, 'Dịch: có kết quả', findings)

  await page.goto('/chat')
  await expect(page.getByRole('button', { name: /^(Ordering coffee|Job interview|Checking in)/ }).first()).toBeVisible()
  await scan(page, 'Chat: bắt đầu', findings)
  await page.getByRole('button', { name: /^(Ordering coffee|Job interview|Checking in)/ }).first().click()
  await expect(page).toHaveURL(/\/chat\/[0-9a-f-]{36}$/)
  await expect(page.getByText("Hi! I'm Emma.")).toBeVisible()
  await scan(page, 'Chat: hội thoại', findings)
  // Câu có lỗi để quét cả ô Sửa lỗi câu (Q57; cổng `fake` sửa "goed").
  await page.getByLabel('Tin nhắn tiếng Anh của bạn').fill('I goed to the park.')
  await page.getByRole('button', { name: 'Gửi', exact: true }).click()
  await expect(page.getByText('That sounds great!')).toBeVisible()
  await expect(page.getByTestId('chat-correction')).toBeVisible()
  await expect(page.getByRole('button', { name: /^Điền câu gợi ý vào khung chat/ }).first()).toBeVisible()
  await scan(page, 'Chat: gợi ý đang mở', findings)

  await page.goto('/duong-dan-khong-ton-tai')
  await expect(page.getByRole('heading', { level: 1, name: 'Không tìm thấy trang' })).toBeVisible()
  await scan(page, 'Trang 404', findings)

  await report(findings, testInfo)
})

test('chế độ tối: không có vi phạm axe mức serious/critical', async ({ page }, testInfo) => {
  test.setTimeout(240_000)
  const findings: Finding[] = []
  await registerNewUser(page)
  const categoryId = await createCategory(page, 'Du lịch')
  await addWords(page, categoryId, [{ term: 'airport', meaning: 'sân bay', example: 'We arrived at the airport.' }])

  // Chế độ tối dùng bộ token khác (class .dark trên <html>). Người dùng mới có giao diện "Theo hệ thống" nên giả lập
  // hệ điều hành đang ở chế độ tối rồi quét lại các màn tiêu biểu.
  await page.emulateMedia({ colorScheme: 'dark' })
  const darkScreens: [string, string][] = [
    ['/', 'Tổng quan (tối)'],
    [`/categories/${categoryId}`, 'Chi tiết danh mục (tối)'],
    ['/review?mode=daily', 'Kiểm tra: chọn phạm vi (tối)'],
    ['/grammar', 'Ngữ pháp: danh sách (tối)'],
    ['/settings', 'Cài đặt (tối)'],
    ['/shadowing', 'Shadowing (tối)'],
    ['/translate', 'Dịch (tối)'],
    ['/chat', 'Chat: bắt đầu (tối)'],
  ]
  for (const [path, screen] of darkScreens) {
    await page.goto(path)
    await expect(page.locator('html')).toHaveClass(/(^|\s)dark(\s|$)/)
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible()
    await scan(page, screen, findings)
  }

  // Dịch có kết quả và hội thoại Chat ở chế độ tối.
  await page.goto('/translate')
  await page.getByPlaceholder('Nhập từ, câu hoặc đoạn văn cần dịch...').fill('We need to streamline the process.')
  await page.getByRole('button', { name: 'Dịch ngay' }).click()
  await expect(page.getByText('Đây là bản dịch mẫu.')).toBeVisible()
  await scan(page, 'Dịch: có kết quả (tối)', findings)

  await page.goto('/chat')
  await page.getByRole('button', { name: /^(Ordering coffee|Job interview|Checking in)/ }).first().click()
  await expect(page.getByText("Hi! I'm Emma.")).toBeVisible()
  await scan(page, 'Chat: hội thoại (tối)', findings)
  // Câu có lỗi để quét cả ô Sửa lỗi câu (Q57; cổng `fake` sửa "goed").
  await page.getByLabel('Tin nhắn tiếng Anh của bạn').fill('I goed to the park.')
  await page.getByRole('button', { name: 'Gửi', exact: true }).click()
  await expect(page.getByText('That sounds great!')).toBeVisible()
  await expect(page.getByTestId('chat-correction')).toBeVisible()
  await expect(page.getByRole('button', { name: /^Điền câu gợi ý vào khung chat/ }).first()).toBeVisible()
  await scan(page, 'Chat: gợi ý đang mở (tối)', findings)

  await page.goto('/review?mode=daily')
  await page.getByRole('button', { name: 'Bắt đầu' }).click()
  await page.getByRole('button', { name: 'Không biết' }).click()
  await expect(reviewStage(page).getByRole('status')).toContainText('Sai rồi!')
  await scan(page, 'Kiểm tra: phản hồi sai (tối)', findings)

  await page.goto(`/categories/${categoryId}`)
  await page.getByRole('button', { name: 'Tạo danh mục mới' }).click()
  await expect(page.getByRole('dialog', { name: 'Tạo danh mục mới' }).getByLabel('Tên danh mục')).toBeVisible()
  await scan(page, 'Hộp thoại Tạo danh mục (tối)', findings)
  await page.keyboard.press('Escape')
  await page.getByRole('button', { name: 'Xóa danh mục Du lịch' }).click()
  await expect(page.getByRole('dialog', { name: 'Xóa danh mục?' })).toBeVisible()
  await scan(page, 'Hộp thoại xác nhận xóa (tối)', findings)

  await report(findings, testInfo)
})
