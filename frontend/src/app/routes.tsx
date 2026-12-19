import type { RouteObject } from 'react-router'

import { AppShell } from '@/app/layout/AppShell'
import { FeatureRoute } from '@/app/layout/FeatureRoute'
import { NotFoundPage } from '@/app/NotFoundPage'
import { LoginPage } from '@/features/auth/pages/LoginPage'
import { RegisterPage } from '@/features/auth/pages/RegisterPage'
import { GuestOnly, RequireAuth } from '@/features/auth/RequireAuth'
import { ChatConversationPage } from '@/features/chat/pages/ChatConversationPage'
import { ChatStartPage } from '@/features/chat/pages/ChatStartPage'
import { DashboardPage } from '@/features/dashboard/pages/DashboardPage'
import { GrammarDetailPage } from '@/features/grammar/pages/GrammarDetailPage'
import { GrammarFormPage } from '@/features/grammar/pages/GrammarFormPage'
import { GrammarListPage } from '@/features/grammar/pages/GrammarListPage'
import { ImportPage } from '@/features/importing/pages/ImportPage'
import { LessonDetailPage } from '@/features/lessons/pages/LessonDetailPage'
import { LessonPracticePage } from '@/features/lessons/pages/LessonPracticePage'
import { LessonsPage } from '@/features/lessons/pages/LessonsPage'
import { ReviewPage } from '@/features/review/pages/ReviewPage'
import { ReviewSummaryPage } from '@/features/review/pages/ReviewSummaryPage'
import { SettingsPage } from '@/features/settings/pages/SettingsPage'
import { ShadowingPage } from '@/features/shadowing/pages/ShadowingPage'
import { TranslatePage } from '@/features/translation/pages/TranslatePage'
import { CategoriesPage } from '@/features/vocabulary/pages/CategoriesPage'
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
          { path: '/', element: <DashboardPage /> },
          { path: '/categories/new', element: <CategoriesPage create /> },
          { path: '/categories/:id?', element: <CategoriesPage /> },
          { path: '/words/new', element: <WordCreatePage /> },
          { path: '/words/:id/edit', element: <WordEditPage /> },
          { path: '/review', element: <ReviewPage /> },
          { path: '/review/sessions/:id/summary', element: <ReviewSummaryPage /> },
          { path: '/grammar', element: <GrammarListPage /> },
          { path: '/grammar/new', element: <GrammarFormPage /> },
          { path: '/grammar/:id/edit', element: <GrammarFormPage /> },
          { path: '/grammar/:id', element: <GrammarDetailPage /> },
          { path: '/settings', element: <SettingsPage /> },
          { path: '/import', element: <ImportPage /> },
          { path: '/lessons', element: <LessonsPage /> },
          { path: '/lessons/:session', element: <LessonDetailPage /> },
          { path: '/lessons/:session/practice', element: <LessonPracticePage /> },
          { element: <FeatureRoute feature="translation" />, children: [{ path: '/translate', element: <TranslatePage /> }] },
          { element: <FeatureRoute feature="shadowing" />, children: [{ path: '/shadowing', element: <ShadowingPage /> }] },
          { element: <FeatureRoute feature="chat" />, 
            children: [
              { path: '/chat', element: <ChatStartPage /> },
              { path: '/chat/:id', element: <ChatConversationPage /> },
            ],
          },
        ],
      },
    ],
  },
  { path: '*', element: <NotFoundPage /> },
]
