import { createBrowserRouter, RouterProvider } from 'react-router'

import { NotFoundPage } from '@/app/NotFoundPage'
import { StartPage } from '@/features/system/StartPage'

/**
 * Bảng route. Task 4 chỉ có trang khởi động; các màn hình theo thiết kế Stitch (.stitch/designs) được thêm
 * dần từ Task 5 (đăng nhập, đăng ký) và Task 9 (AppShell).
 */
const router = createBrowserRouter([
  { path: '/', element: <StartPage /> },
  { path: '*', element: <NotFoundPage /> },
])

export function AppRouter() {
  return <RouterProvider router={router} />
}
