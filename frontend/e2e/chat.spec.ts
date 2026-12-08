import { expect, test } from '@playwright/test'

import { registerNewUser } from './helpers'

/**
 * Phát hành Chat (Task 52): backend chạy profile dev với FEATURE_CHAT=true và nhà cung cấp `fake` (không cần key).
 * FakeAiGateway luôn mở hội thoại "Daily life" với nhân vật Emma (không phụ thuộc chủ đề nhập), và luôn trả lời
 * "That sounds great! What do you usually do on weekends?" kèm 3 gợi ý, nên kịch bản kiểm đúng các câu cố định đó.
 * Khối sửa câu (Q57) chỉ có khi tin chứa từ sai "goed" (sửa thành "went").
 * Việc chữ hiện dần theo từng `delta` được kiểm bằng Vitest (`ChatConversationPage.test.tsx`, stream do test điều khiển).
 */
const FAKE_OPENING = "Hi! I'm Emma. Let's talk about your daily life. How was your day?"
const FAKE_REPLY = 'That sounds great! What do you usually do on weekends?'

test.describe('Chat AI', () => {
  test('bắt đầu từ chủ đề gợi ý, chat một lượt, gợi ý chỉ điền ô nhập, tải lại vẫn còn, xóa hội thoại', async ({
    page,
  }) => {
    await registerNewUser(page)

    // Thẻ Chat trên Tổng quan và mục Sidebar đã bấm được, không còn "Sắp ra mắt".
    await expect(page.getByRole('link', { name: /Chat AI/ }).first()).toBeVisible()
    const nav = page.getByRole('navigation', { name: 'Điều hướng chính' })
    await expect(nav.locator('[aria-disabled="true"]', { hasText: 'Chat AI' })).toHaveCount(0)
    await nav.getByRole('link', { name: 'Chat AI' }).click()
    await expect(page).toHaveURL(/\/chat$/)
    await expect(page.getByRole('heading', { level: 1, name: 'Chat AI' })).toBeVisible()

    // Trạng thái trống của lịch sử và 3 chủ đề gợi ý thật từ backend.
    await expect(page.getByText('Chưa có hội thoại nào')).toBeVisible()
    const topics = page.getByRole('button', { name: /^(Ordering coffee|Job interview|Checking in)/ })
    await expect(topics).toHaveCount(3)

    // Bấm chủ đề gợi ý ⇒ tạo hội thoại và vào màn hội thoại với lời chào.
    await topics.first().click()
    await expect(page).toHaveURL(/\/chat\/[0-9a-f-]{36}$/)
    await expect(page.getByText(FAKE_OPENING)).toBeVisible()
    await expect(page.getByText('Nhân vật: Emma • Chủ đề: Daily life')).toBeVisible()
    const conversationUrl = page.url()

    // Gửi tin: phản hồi là luồng SSE thật; câu trả lời hiện đủ và khối <suggestions> không lọt ra màn hình.
    const input = page.getByLabel('Tin nhắn tiếng Anh của bạn')
    await input.fill('I had a great day.')
    const streamed = page.waitForResponse(
      (response) => response.url().includes('/messages') && response.request().method() === 'POST',
    )
    await page.getByRole('button', { name: 'Gửi', exact: true }).click()
    const response = await streamed
    expect(response.headers()['content-type']).toContain('text/event-stream')
    const log = page.getByRole('region', { name: 'Tin nhắn hội thoại' })
    await expect(log.getByText('I had a great day.')).toBeVisible()
    await expect(log.getByText(FAKE_REPLY)).toBeVisible()
    await expect(log).not.toContainText('<suggestions>')
    // Câu đúng thì không có ô sửa lỗi; khối <memo> (Q58) không bao giờ hiện ra.
    await expect(page.getByTestId('chat-correction')).toHaveCount(0)
    await expect(log).not.toContainText('<memo>')
    await expect(log).not.toContainText('The learner is chatting')
    await expect(page.getByTestId('remaining')).toHaveText('Hôm nay còn 98 lượt chat')
    await expect(input).toHaveValue('')

    // Bảng gợi ý mở sẵn; đóng rồi mở lại được. Gợi ý chỉ điền vào ô nhập, không tự gửi.
    const hint = page.getByRole('button', { name: 'Gợi ý', exact: true })
    await expect(hint).toHaveAttribute('aria-expanded', 'true')
    await hint.click()
    await expect(hint).toHaveAttribute('aria-expanded', 'false')
    await hint.click()
    await page.getByRole('button', { name: 'Điền câu gợi ý vào khung chat: I like reading books. Tôi thích đọc sách.' }).click()
    await expect(input).toHaveValue('I like reading books.')
    await expect(log.getByText('I like reading books.')).toHaveCount(0)

    // Tải lại vẫn còn hội thoại (3 tin: lời chào, tin của bạn, câu trả lời; gợi ý chưa gửi nên không tính).
    await page.reload()
    await expect(page.getByText(FAKE_OPENING)).toBeVisible()
    await expect(page.getByText('I had a great day.')).toBeVisible()
    await expect(page.getByText(FAKE_REPLY)).toBeVisible()
    expect(page.url()).toBe(conversationUrl)

    // Lịch sử ở màn bắt đầu, rồi xóa có xác nhận.
    await page.goto('/chat')
    await expect(page.getByText('Emma • 3 tin nhắn')).toBeVisible()
    await page.getByRole('button', { name: 'Xóa hội thoại Daily life' }).click()
    const dialog = page.getByRole('dialog', { name: 'Xóa hội thoại này?' })
    await expect(dialog).toBeVisible()
    await dialog.getByRole('button', { name: 'Xóa hội thoại' }).click()
    await expect(page.getByText('Chưa có hội thoại nào')).toBeVisible()

    // Hội thoại đã xóa không còn mở được.
    const gone = await page.request.get(conversationUrl.replace(/.*\/chat\//, '/api/v1/conversations/'))
    expect(gone.status()).toBe(404)
  })

  test('tự nhập chủ đề để bắt đầu hội thoại', async ({ page }) => {
    await registerNewUser(page)
    await page.goto('/chat')

    const start = page.getByRole('button', { name: 'Bắt đầu', exact: true })
    await expect(start).toBeDisabled()
    await page.getByLabel('Chủ đề hội thoại').fill('Đặt phòng khách sạn')
    await start.click()
    await expect(page).toHaveURL(/\/chat\/[0-9a-f-]{36}$/)
    await expect(page.getByText(FAKE_OPENING)).toBeVisible()

    // Quay lại thấy hội thoại trong lịch sử và mở lại được.
    await page.getByRole('link', { name: 'Hội thoại mới' }).click()
    await expect(page).toHaveURL(/\/chat$/)
    await page.getByRole('link', { name: 'Mở hội thoại Daily life' }).click()
    await expect(page.getByText(FAKE_OPENING)).toBeVisible()
  })

  test('câu có lỗi: hiện ô Sửa lỗi câu dưới tin của bạn, tải lại vẫn còn', async ({ page }) => {
    await registerNewUser(page)
    await page.goto('/chat')
    await page.getByLabel('Chủ đề hội thoại').fill('Cuối tuần')
    await page.getByRole('button', { name: 'Bắt đầu', exact: true }).click()
    await expect(page.getByText(FAKE_OPENING)).toBeVisible()

    await page.getByLabel('Tin nhắn tiếng Anh của bạn').fill('I goed to the park.')
    await page.getByRole('button', { name: 'Gửi', exact: true }).click()
    const log = page.getByRole('region', { name: 'Tin nhắn hội thoại' })
    await expect(log.getByText(FAKE_REPLY)).toBeVisible()
    const correction = page.getByTestId('chat-correction')
    await expect(correction).toHaveCount(1)
    await expect(correction).toContainText('Sửa lỗi câu')
    await expect(correction).toContainText('I went to the park.')
    await expect(correction).toContainText('Quá khứ của go là went, không phải goed.')
    await expect(log).not.toContainText('<correction>')

    await page.reload()
    await expect(page.getByTestId('chat-correction')).toContainText('I went to the park.')
  })
})
