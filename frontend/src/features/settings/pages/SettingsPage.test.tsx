import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http } from 'msw'
import { describe, expect, it } from 'vitest'

import { problem } from '@/test/authHandlers'
import { currentUrl, renderApp } from '@/test/renderApp'
import { server } from '@/test/server'
import { settingsHandlers } from '@/test/settingsHandlers'

const html = () => document.documentElement

function setup(options?: Parameters<typeof settingsHandlers>[0]) {
  const api = settingsHandlers(options)
  server.use(...api.handlers)
  const view = renderApp('/settings')
  return { api, ...view, user: userEvent.setup() }
}

describe('SettingsPage', () => {
  it('Sidebar có lối vào Cài đặt; trang có đủ các mục', async () => {
    const api = settingsHandlers()
    server.use(...api.handlers)
    const { router } = renderApp('/')
    const user = userEvent.setup()

    await user.click(await screen.findByRole('link', { name: 'Cài đặt' }))
    expect(currentUrl(router)).toBe('/settings')
    expect(await screen.findByRole('heading', { level: 1, name: 'Cài đặt' })).toBeInTheDocument()
    for (const name of ['Hồ sơ và mục tiêu', 'Giao diện', 'Đổi mật khẩu', 'Vùng nguy hiểm']) {
      expect(screen.getByRole('heading', { level: 2, name })).toBeInTheDocument()
    }
  })

  it('điền sẵn cài đặt hiện tại; múi giờ là danh sách IANA', async () => {
    setup()

    expect(await screen.findByLabelText('Tên hiển thị')).toHaveValue('Minh Anh')
    expect(screen.getByLabelText('Mục tiêu mỗi ngày (số từ)')).toHaveValue(25)
    const timezone = screen.getByLabelText('Múi giờ')
    expect(timezone).toHaveValue('Asia/Ho_Chi_Minh')
    expect(within(timezone).getByRole('option', { name: 'Europe/London' })).toBeInTheDocument()
  })

  it('lưu cài đặt: gửi đúng dữ liệu, Sidebar cập nhật và báo đã lưu', async () => {
    const { api, user } = setup()

    const name = await screen.findByLabelText('Tên hiển thị')
    await user.clear(name)
    await user.type(name, '  Lan Chi  ')
    const goal = screen.getByLabelText('Mục tiêu mỗi ngày (số từ)')
    await user.clear(goal)
    await user.type(goal, '40')
    await user.selectOptions(screen.getByLabelText('Múi giờ'), 'Europe/London')
    await user.click(screen.getByRole('button', { name: 'Lưu thay đổi' }))

    await waitFor(() => expect(api.state.settingsRequests).toHaveLength(1))
    expect(api.state.settingsRequests[0]).toEqual({
      displayName: 'Lan Chi',
      dailyGoal: 40,
      timezone: 'Europe/London',
    })
    expect(await screen.findByText('Đã lưu cài đặt.')).toBeInTheDocument()
    expect(screen.getByText('Mục tiêu: 40 từ/ngày')).toBeInTheDocument()
    expect(screen.getByText('Lan Chi')).toBeInTheDocument()
  })

  it('lỗi validate hiện ở từng ô và không gửi request', async () => {
    const { api, user } = setup()

    await user.clear(await screen.findByLabelText('Tên hiển thị'))
    const goal = screen.getByLabelText('Mục tiêu mỗi ngày (số từ)')
    await user.clear(goal)
    await user.type(goal, '201')
    await user.click(screen.getByRole('button', { name: 'Lưu thay đổi' }))

    const name = screen.getByLabelText('Tên hiển thị')
    expect(name).toHaveAccessibleDescription('Vui lòng nhập tên hiển thị. 0/60')
    expect(name).toHaveFocus()
    expect(goal).toHaveAccessibleDescription('Mục tiêu là số nguyên từ 1 đến 200.')
    expect(api.state.settingsRequests).toHaveLength(0)

    await user.clear(goal)
    await user.type(goal, '0')
    await user.click(screen.getByRole('button', { name: 'Lưu thay đổi' }))
    expect(goal).toHaveAccessibleDescription('Mục tiêu là số nguyên từ 1 đến 200.')
    expect(api.state.settingsRequests).toHaveLength(0)
  })

  it('backend từ chối múi giờ (400) thì báo ở ô Múi giờ', async () => {
    const api = settingsHandlers()
    api.state.me = { ...api.state.me, timezone: 'Invalid/Zone' }
    server.use(...api.handlers)
    renderApp('/settings')
    const user = userEvent.setup()

    // Múi giờ hiện tại luôn có trong danh sách dù trình duyệt không biết.
    expect(await screen.findByLabelText('Múi giờ')).toHaveValue('Invalid/Zone')
    await user.click(screen.getByRole('button', { name: 'Lưu thay đổi' }))

    expect(await screen.findByText('Múi giờ không hợp lệ.')).toBeInTheDocument()
    expect(screen.getByLabelText('Múi giờ')).toHaveAttribute('aria-invalid', 'true')
  })

  it('lỗi mạng khi lưu thì hiện thông báo chung', async () => {
    const { user } = setup()
    server.use(http.patch('/api/v1/users/me/settings', () => problem(500, 'INTERNAL_ERROR')))

    await user.click(await screen.findByRole('button', { name: 'Lưu thay đổi' }))
    expect(await screen.findByRole('alert')).toHaveTextContent('Đã có lỗi xảy ra, vui lòng thử lại.')
  })

  it('đổi mật khẩu thành công: gửi mật khẩu cũ và mới, xóa trắng form', async () => {
    const { api, user } = setup()

    await user.type(await screen.findByLabelText('Mật khẩu hiện tại'), 'matkhau123')
    await user.type(screen.getByLabelText('Mật khẩu mới'), 'matkhaumoi1')
    await user.type(screen.getByLabelText('Nhập lại mật khẩu mới'), 'matkhaumoi1')
    await user.click(screen.getByRole('button', { name: 'Đổi mật khẩu' }))

    expect(await screen.findByText('Đã đổi mật khẩu.')).toBeInTheDocument()
    expect(api.state.passwordRequests).toEqual([{ currentPassword: 'matkhau123', newPassword: 'matkhaumoi1' }])
    expect(screen.getByLabelText('Mật khẩu hiện tại')).toHaveValue('')
    expect(screen.getByLabelText('Mật khẩu mới')).toHaveValue('')
  })

  it('đổi mật khẩu: kiểm tra độ dài và nhập lại không khớp trước khi gửi', async () => {
    const { api, user } = setup()

    await user.type(await screen.findByLabelText('Mật khẩu mới'), 'ngan')
    await user.type(screen.getByLabelText('Nhập lại mật khẩu mới'), 'khac')
    await user.click(screen.getByRole('button', { name: 'Đổi mật khẩu' }))

    expect(screen.getByLabelText('Mật khẩu hiện tại')).toHaveAccessibleDescription(
      'Vui lòng nhập mật khẩu hiện tại.',
    )
    expect(screen.getByLabelText('Mật khẩu mới')).toHaveAccessibleDescription('Mật khẩu mới cần ít nhất 8 ký tự.')
    expect(screen.getByLabelText('Nhập lại mật khẩu mới')).toHaveAccessibleDescription(
      'Mật khẩu nhập lại không khớp.',
    )
    expect(api.state.passwordRequests).toHaveLength(0)
  })

  it('sai mật khẩu hiện tại (400) thì báo ở ô đó', async () => {
    const { user } = setup()

    await user.type(await screen.findByLabelText('Mật khẩu hiện tại'), 'saimatkhau')
    await user.type(screen.getByLabelText('Mật khẩu mới'), 'matkhaumoi1')
    await user.type(screen.getByLabelText('Nhập lại mật khẩu mới'), 'matkhaumoi1')
    await user.click(screen.getByRole('button', { name: 'Đổi mật khẩu' }))

    const current = screen.getByLabelText('Mật khẩu hiện tại')
    await waitFor(() => expect(current).toHaveAccessibleDescription('Mật khẩu hiện tại không đúng.'))
    expect(current).toHaveFocus()
  })

  it('xóa tài khoản: hỏi xác nhận, nhập lại mật khẩu, xong về Đăng nhập', async () => {
    const { api, router, user } = setup()

    await user.click(await screen.findByRole('button', { name: 'Xóa tài khoản' }))
    const dialog = await screen.findByRole('dialog', { name: 'Xóa tài khoản vĩnh viễn?' })

    // Chưa nhập mật khẩu thì không gửi.
    await user.click(within(dialog).getByRole('button', { name: 'Xóa vĩnh viễn' }))
    expect(within(dialog).getByLabelText('Mật khẩu')).toHaveAccessibleDescription('Vui lòng nhập mật khẩu.')
    expect(api.state.deleteRequests).toHaveLength(0)

    await user.type(within(dialog).getByLabelText('Mật khẩu'), 'matkhau123')
    await user.click(within(dialog).getByRole('button', { name: 'Xóa vĩnh viễn' }))

    await waitFor(() => expect(currentUrl(router)).toBe('/login'))
    expect(api.state.deleteRequests).toEqual([{ password: 'matkhau123' }])
    expect(await screen.findByRole('heading', { name: 'Đăng nhập' })).toBeInTheDocument()
  })

  it('xóa tài khoản sai mật khẩu thì báo lỗi, vẫn ở hộp thoại; Hủy thì đóng', async () => {
    const { api, router, user } = setup()

    await user.click(await screen.findByRole('button', { name: 'Xóa tài khoản' }))
    const dialog = await screen.findByRole('dialog')
    await user.type(within(dialog).getByLabelText('Mật khẩu'), 'saimatkhau{Enter}')

    await waitFor(() =>
      expect(within(dialog).getByLabelText('Mật khẩu')).toHaveAccessibleDescription('Mật khẩu không đúng.'),
    )
    expect(api.state.deleteRequests).toHaveLength(1)
    expect(currentUrl(router)).toBe('/settings')

    await user.click(within(dialog).getByRole('button', { name: 'Hủy' }))
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
    expect(screen.getByRole('button', { name: 'Xóa tài khoản' })).toHaveFocus()
  })

  it('bật tắt chế độ tối: áp dụng ngay lên <html>, lưu qua API và localStorage', async () => {
    const { api, user } = setup({ theme: 'LIGHT' })

    const dark = await screen.findByRole('radio', { name: 'Tối' })
    expect(screen.getByRole('radio', { name: 'Sáng' })).toBeChecked()
    expect(html()).not.toHaveClass('dark')

    await user.click(dark)
    expect(html()).toHaveClass('dark')
    expect(dark).toBeChecked()
    expect(localStorage.getItem('vocasmart-theme')).toBe('DARK')
    await waitFor(() => expect(api.state.settingsRequests).toEqual([{ theme: 'DARK' }]))

    await user.click(screen.getByRole('radio', { name: 'Sáng' }))
    expect(html()).not.toHaveClass('dark')
    expect(localStorage.getItem('vocasmart-theme')).toBe('LIGHT')
    await waitFor(() => expect(api.state.settingsRequests).toHaveLength(2))
    expect(api.state.settingsRequests[1]).toEqual({ theme: 'LIGHT' })
  })

  it('lưu giao diện lỗi thì trả lại lựa chọn cũ và báo lỗi', async () => {
    const { user } = setup({ theme: 'LIGHT' })
    server.use(http.patch('/api/v1/users/me/settings', () => problem(500, 'INTERNAL_ERROR')))

    await user.click(await screen.findByRole('radio', { name: 'Tối' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Chưa lưu được giao diện.')
    expect(screen.getByRole('radio', { name: 'Sáng' })).toBeChecked()
    expect(html()).not.toHaveClass('dark')
    expect(localStorage.getItem('vocasmart-theme')).toBe('LIGHT')
  })

  it('cài đặt đã lưu là Tối thì áp dụng khi vào ứng dụng (đăng nhập trên máy khác)', async () => {
    setup({ theme: 'DARK' })

    expect(await screen.findByRole('radio', { name: 'Tối' })).toBeChecked()
    expect(html()).toHaveClass('dark')
    expect(localStorage.getItem('vocasmart-theme')).toBe('DARK')
  })
})
