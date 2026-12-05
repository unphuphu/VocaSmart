import type { RouteObject } from 'react-router'

import { HomePlaceholder } from '@/app/HomePlaceholder'
import { NotFoundPage } from '@/app/NotFoundPage'
import { LoginPage } from '@/features/auth/pages/LoginPage'
import { RegisterPage } from '@/features/auth/pages/RegisterPage'
import { GuestOnly, RequireAuth } from '@/features/auth/RequireAuth'

/**
 * Bảng route (kiến trúc mục 9.2). Tách khỏi router.tsx để test dựng lại bằng createMemoryRouter.
 * Mọi trang trong ứng dụng nằm dưới RequireAuth.
 */
export const routes: RouteObject[] = [
  {
    element: <GuestOnly />,
    children: [
      { path: '/login', element: <LoginPage /> },
      { path: '/register', element: <RegisterPage /> },
    ],
  },
  {
    element: <RequireAuth />,
    children: [{ path: '/', element: <HomePlaceholder /> }],
  },
  { path: '*', element: <NotFoundPage /> },
]
