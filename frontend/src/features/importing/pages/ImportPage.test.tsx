import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'

import { signedInHandlers } from '@/test/authHandlers'
import { importHandlers, lessonHandlers, previewResponse } from '@/test/lessonHandlers'
import { currentUrl, renderApp } from '@/test/renderApp'
import { server } from '@/test/server'

const FENCED = '```json\n{"format": "vocasmart-import", "version": 1, "session": 20}\n```'

function setup(preview = previewResponse(), history: Parameters<typeof importHandlers>[1] = []) {
  const api = importHandlers(preview, history)
  server.use(...signedInHandlers(), ...api.handlers, ...lessonHandlers().handlers)
  return api
}

async function paste(user: ReturnType<typeof userEvent.setup>, text: string) {
  const box = await screen.findByLabelText('Dán JSON')
  await user.click(box)
  await user.paste(text)
}

describe('ImportPage', () => {
  it('bấm Kiểm tra gửi nguyên văn nội dung (kể cả khung ```json) và hiện xem trước theo chủ đề', async () => {
    const api = setup()
    renderApp('/import')
    const user = userEvent.setup()

    await paste(user, FENCED)
    await user.click(screen.getByRole('button', { name: 'Kiểm tra' }))

    const preview = await screen.findByRole('region', { name: 'Xem trước' })
    expect(api.previewBodies[0]).toEqual({
      content: FENCED,
      options: { stripMeaningParentheses: true, updateExistingWords: false, topicCategories: {} },
    })
    expect(within(preview).getByText('Buổi 20')).toBeInTheDocument()
    const table = within(preview).getByRole('table', { name: 'Từ vựng chủ đề Máy tính & Internet' })
    expect(within(table).getByText('laptop')).toHaveAttribute('lang', 'en')
    expect(within(table).getByText('Đã bỏ phần trong ngoặc ở nghĩa để chấm gõ nghĩa đúng.')).toBeInTheDocument()
    expect(within(table).getByText('Cảnh báo')).toBeInTheDocument()
    expect(within(preview).getByText('Tiêu đề quá dài.')).toBeInTheDocument()
    expect(within(preview).getByText('Past Simple')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Nhập 2 mục' })).toBeEnabled()
  })

  it('ô trống thì báo lỗi, không gửi', async () => {
    const api = setup()
    renderApp('/import')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Kiểm tra' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Hãy dán JSON hoặc chọn file trước.')
    expect(api.previewBodies).toHaveLength(0)
  })

  it('file lỗi hiện lý do và không có nút Nhập', async () => {
    setup(previewResponse({ fileValid: false, fileIssues: [{ code: 'NOT_JSON', field: null }], topics: [], grammar: [] }))
    renderApp('/import')
    const user = userEvent.setup()

    await paste(user, 'xin lỗi')
    await user.click(screen.getByRole('button', { name: 'Kiểm tra' }))

    expect(await screen.findByText('Không nhập được file này')).toBeInTheDocument()
    expect(screen.getByText(/Không đọc được JSON/)).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: /^Nhập \d+ mục$/ })).not.toBeInTheDocument()
  })

  it('chọn danh mục có sẵn cho chủ đề thì kiểm tra lại với topicCategories', async () => {
    const api = setup()
    renderApp('/import')
    const user = userEvent.setup()

    await paste(user, FENCED)
    await user.click(screen.getByRole('button', { name: 'Kiểm tra' }))
    const select = await screen.findByLabelText('Nhập vào danh mục')
    expect(within(select).getByRole('option', { name: 'Danh mục mới "Máy tính & Internet"' })).toBeInTheDocument()
    await user.selectOptions(select, 'cat-tech')

    await waitFor(() => expect(api.previewBodies).toHaveLength(2))
    expect(api.previewBodies[1]).toMatchObject({ options: { topicCategories: { 'Máy tính & Internet': 'cat-tech' } } })
  })

  it('nhập xong báo số mục và mở buổi vừa nhập', async () => {
    const api = setup()
    const { router } = renderApp('/import')
    const user = userEvent.setup()

    await paste(user, FENCED)
    await user.click(screen.getByLabelText('Cập nhật nghĩa của từ đã có'))
    await user.click(screen.getByRole('button', { name: 'Kiểm tra' }))
    await user.click(await screen.findByRole('button', { name: 'Nhập 2 mục' }))

    await waitFor(() => expect(currentUrl(router)).toBe('/lessons/20'))
    expect(api.commitBodies[0]).toMatchObject({ content: FENCED, options: { updateExistingWords: true } })
    expect(await screen.findByText('Đã nhập 2 từ, 0 cấu trúc, bỏ qua 1.')).toBeInTheDocument()
  })

  it('sửa nội dung sau khi kiểm tra thì ẩn xem trước cũ', async () => {
    setup()
    renderApp('/import')
    const user = userEvent.setup()

    await paste(user, FENCED)
    await user.click(screen.getByRole('button', { name: 'Kiểm tra' }))
    await screen.findByRole('region', { name: 'Xem trước' })
    await user.type(screen.getByLabelText('Dán JSON'), ' ')

    expect(screen.queryByRole('region', { name: 'Xem trước' })).not.toBeInTheDocument()
  })

  it('lịch sử nhập có liên kết tới buổi và hoàn tác sau khi xác nhận', async () => {
    const api = setup(previewResponse(), [
      {
        id: 'imp-9',
        session: 20,
        source: 'mistral',
        wordsCreated: 45,
        wordsUpdated: 0,
        grammarCreated: 1,
        skipped: 1,
        createdAt: '2026-12-16T09:00:00Z',
      },
    ])
    renderApp('/import')
    const user = userEvent.setup()

    const history = await screen.findByRole('region', { name: 'Lịch sử nhập' })
    expect(await within(history).findByRole('link', { name: 'Buổi 20' })).toHaveAttribute('href', '/lessons/20')
    expect(within(history).getByText('45 từ mới · 1 cấu trúc')).toBeInTheDocument()
    await user.click(within(history).getByRole('button', { name: /Hoàn tác lần nhập Buổi 20/ }))
    const dialog = await screen.findByRole('dialog', { name: 'Hoàn tác lần nhập này?' })
    expect(dialog).toHaveTextContent('Sẽ xóa 45 từ và 1 cấu trúc')
    await user.click(within(dialog).getByRole('button', { name: 'Hoàn tác' }))

    await waitFor(() => expect(api.undone).toEqual(['imp-9']))
    expect(await screen.findByText('Đã hoàn tác: xóa 2 từ, 0 cấu trúc.')).toBeInTheDocument()
  })
})
