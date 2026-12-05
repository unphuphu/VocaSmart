import type { RouteObject } from 'react-router'

import { AppShell } from '@/app/layout/AppShell'
import { FeatureRoute } from '@/app/layout/FeatureRoute'
import { NotFoundPage } from '@/app/NotFoundPage'
import { DashboardPlaceholder, UnderConstructionPage } from '@/app/placeholders'
import { LoginPage } from '@/features/auth/pages/LoginPage'
import { RegisterPage } from '@/features/auth/pages/RegisterPage'
import { GuestOnly, RequireAuth } from '@/features/auth/RequireAuth'
import { ReviewPage } from '@/features/review/pages/ReviewPage'
import { CategoriesPage } from '@/features/vocabulary/pages/CategoriesPage'
import { CategoryCreatePage } from '@/features/vocabulary/pages/CategoryCreatePage'
import { WordCreatePage, WordEditPage } from '@/features/vocabulary/pages/WordFormPage'

/**
 * Bảng route (kiến trúc mục 9.2). Tách khỏi router.tsx để test dựng lại bằng createMemoryRouter.
 * Mọi trang trong ứng dụng nằm dưới RequireAuth + AppShell; route v1.1 đi qua FeatureRoute.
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
    children: [
      {
        element: <AppShell />,
        children: [
          { path: '/', element: <DashboardPlaceholder /> },
          { path: '/categories/new', element: <CategoryCreatePage /> },
          { path: '/categories/:id?', element: <CategoriesPage /> },
          { path: '/words/new', element: <WordCreatePage /> },
          { path: '/words/:id/edit', element: <WordEditPage /> },
          { path: '/review', element: <ReviewPage /> },
          {
            path: '/review/sessions/:id/summary',
            element: <UnderConstructionPage title="Tổng hợp kết quả" icon="fact_check" />,
          },
          { path: '/grammar/*', element: <UnderConstructionPage title="Ngữ pháp tiếng Anh" icon="menu_book" /> },
          { element: <FeatureRoute feature="translation" />, children: [{ path: '/translate' }] },
          { element: <FeatureRoute feature="shadowing" />, children: [{ path: '/shadowing' }] },
          { element: <FeatureRoute feature="chat" />, children: [{ path: '/chat/*' }] },
        ],
      },
    ],
  },
  { path: '*', element: <NotFoundPage /> },
]
