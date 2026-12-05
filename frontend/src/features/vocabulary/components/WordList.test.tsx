import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'

import { signedInHandlers } from '@/test/authHandlers'
import { category, categoryHandlers, word } from '@/test/categoryHandlers'
import { currentUrl, renderApp } from '@/test/renderApp'
import { server } from '@/test/server'

const travel = category({ name: 'Du lịch', wordCount: 12 })

/** 11 từ "wordN" (mới nhất trước) và một từ có đủ thông tin. */
function travelWords() {
  const coffee = word({
    categoryId: travel.id,
    term: 'coffee',
    partOfSpeech: 'NOUN',
    meaning: 'cà phê',
    example: 'A cup of coffee, please.',
    box: 3,
    mastered: true,
  })
  const others = Array.from({ length: 11 }, (_, i) =>
    word({ categoryId: travel.id, term: `word${11 - i}`, meaning: `nghĩa ${11 - i}` }),
  )
  return [coffee, ...others]
}

function setup() {
  const api = categoryHandlers([travel], travelWords())
  server.use(...signedInHandlers(), ...api.handlers)
  return api
}

function wordList() {
  return screen.findByRole('list', { name: 'Từ vựng trong danh mục Du lịch' })
}

describe('WordList', () => {
  it('mỗi dòng có từ, từ loại kèm nghĩa, ví dụ, huy hiệu có chữ và nút sửa', async () => {
    const api = setup()
    renderApp(`/categories/${travel.id}`)

    const rows = within(await wordList()).getAllByRole('listitem')
    expect(rows).toHaveLength(10)
    const coffee = rows[0]!
    expect(coffee).toHaveTextContent('coffee')
    expect(coffee).toHaveTextContent('Danh từ • cà phê')
    expect(coffee).toHaveTextContent('“A cup of coffee, please.”')
    expect(within(coffee).getByText('Đã thuộc')).toBeInTheDocument()
    expect(within(coffee).getByRole('link', { name: 'Chỉnh sửa từ coffee' })).toHaveAttribute(
      'href',
      `/words/${api.words[0]!.id}/edit`,
    )
    expect(rows[1]).toHaveTextContent('word11')
    expect(within(rows[1]!).getByText('Chưa nhớ')).toBeInTheDocument()
  })

  it('huy hiệu theo hộp Leitner: hộp 0 Chưa nhớ, hộp 1–2 Cần ôn, hộp ≥ 3 Đã thuộc; từ đến hạn có dấu riêng', async () => {
    const words = [
      word({ categoryId: travel.id, term: 'box0', box: 0, dueToday: true }),
      word({ categoryId: travel.id, term: 'box1', box: 1, dueToday: true }),
      word({ categoryId: travel.id, term: 'box2', box: 2, dueToday: false }),
      word({ categoryId: travel.id, term: 'box3', box: 3, mastered: true, dueToday: false }),
      word({ categoryId: travel.id, term: 'box5', box: 5, mastered: true, dueToday: true }),
    ]
    server.use(...signedInHandlers(), ...categoryHandlers([travel], words).handlers)
    renderApp(`/categories/${travel.id}`)

    const rows = within(await wordList()).getAllByRole('listitem')
    const row = (term: string) => rows.find((r) => r.textContent?.includes(term))!
    const expected: [string, string, boolean][] = [
      ['box0', 'Chưa nhớ', true],
      ['box1', 'Cần ôn', true],
      ['box2', 'Cần ôn', false],
      ['box3', 'Đã thuộc', false],
      ['box5', 'Đã thuộc', true],
    ]
    for (const [term, label, due] of expected) {
      const r = row(term)
      expect(within(r).getByText(label)).toBeInTheDocument()
      for (const other of ['Chưa nhớ', 'Cần ôn', 'Đã thuộc'].filter((l) => l !== label)) {
        expect(within(r).queryByText(other)).not.toBeInTheDocument()
      }
      if (due) expect(within(r).getByText('Đến hạn hôm nay')).toBeInTheDocument()
      else expect(within(r).queryByText('Đến hạn hôm nay')).not.toBeInTheDocument()
    }
  })

  it('trình duyệt không hỗ trợ giọng đọc thì không có nút loa', async () => {
    setup()
    renderApp(`/categories/${travel.id}`)

    await wordList()
    expect(screen.queryByRole('button', { name: /Nghe phát âm/ })).not.toBeInTheDocument()
  })

  it('phân trang 10 từ, số trang nằm trên URL', async () => {
    setup()
    const { router } = renderApp(`/categories/${travel.id}`)
    const user = userEvent.setup()

    await wordList()
    expect(screen.getByText('Hiển thị 1–10 trên 12 từ (tối đa 10 từ/trang)')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Trang 1' })).toHaveAttribute('aria-current', 'page')
    expect(screen.getByRole('button', { name: /Trước/ })).toBeDisabled()

    await user.click(screen.getByRole('button', { name: 'Trang 2' }))

    expect(currentUrl(router)).toBe(`/categories/${travel.id}?page=2`)
    expect(await screen.findByText('Hiển thị 11–12 trên 12 từ (tối đa 10 từ/trang)')).toBeInTheDocument()
    expect(within(await wordList()).getAllByRole('listitem')).toHaveLength(2)
    expect(screen.getByRole('button', { name: /Sau/ })).toBeDisabled()
  })

  it('ô tìm ở Topbar lọc theo từ hoặc nghĩa, không phân biệt dấu, và về trang 1', async () => {
    setup()
    const { router } = renderApp(`/categories/${travel.id}?page=2`)
    const user = userEvent.setup()

    await wordList()
    await user.type(screen.getByRole('searchbox', { name: 'Tìm từ vựng trong danh mục' }), 'ca phe')

    await waitFor(() => expect(currentUrl(router)).toBe(`/categories/${travel.id}?q=ca+phe`))
    await waitFor(() => expect(within(screen.getByRole('list', { name: /Từ vựng/ })).getAllByRole('listitem')).toHaveLength(1))
    expect(screen.getByText('Hiển thị 1–1 trên 1 từ (tối đa 10 từ/trang)')).toBeInTheDocument()

    await user.clear(screen.getByRole('searchbox'))
    await user.type(screen.getByRole('searchbox'), 'khongco')
    expect(await screen.findByText('Không tìm thấy từ nào khớp "khongco".')).toBeInTheDocument()
  })

  it('danh mục chưa có từ thì hiện trạng thái trống', async () => {
    const empty = category({ name: 'Trống' })
    server.use(...signedInHandlers(), ...categoryHandlers([empty]).handlers)
    renderApp(`/categories/${empty.id}`)

    expect(await screen.findByRole('heading', { name: 'Danh mục chưa có từ nào' })).toBeInTheDocument()
  })
})
