import { http, HttpResponse } from 'msw'

import type { Dashboard, StudyCalendarData } from '@/features/dashboard/api'

/**
 * Số liệu mẫu cố ý khác số mẫu của Stitch (18 từ cần ôn, 18 / 25, 142 từ…) để test bắt được số viết cứng.
 */
export function dashboard(overrides: Partial<Dashboard> = {}): Dashboard {
  return {
    displayName: 'Minh Anh',
    today: '2026-12-05',
    dueToday: 7,
    reviewedToday: 3,
    dailyGoal: 30,
    totalWords: 64,
    categoryCount: 4,
    sampleCard: {
      wordId: 'w-1',
      term: 'diligent',
      partOfSpeech: 'ADJECTIVE',
      meaning: 'chăm chỉ, cần cù',
      example: 'She is a diligent student.',
      exampleMeaning: 'Cô ấy là một học sinh chăm chỉ.',
      categoryId: 'c-1',
      categoryName: 'Du lịch',
    },
    categories: [
      { id: 'c-1', name: 'Du lịch', dueCount: 5, wordCount: 41 },
      { id: 'c-2', name: 'Phỏng vấn', dueCount: 2, wordCount: 13 },
      { id: 'c-3', name: 'Ẩm thực', dueCount: 0, wordCount: 10 },
    ],
    grammar: {
      tenseCount: 12,
      structureCount: 2,
      learnedTenses: 4,
      currentTense: { id: '00000000-0000-4000-a000-000000000003', titleVi: 'Hiện tại hoàn thành', titleEn: 'Present Perfect' },
    },
    ...overrides,
  }
}

const DAYS_IN_MONTH: Record<string, number> = { '2026-10': 31, '2026-11': 30, '2026-12': 31 }

/** Ngày đã học theo tháng; tháng hiện tại (không gửi `month`) là 2026-12. */
export const STUDIED: Record<string, string[]> = {
  '2026-10': [],
  '2026-11': ['2026-11-20'],
  '2026-12': ['2026-12-01', '2026-12-03', '2026-12-05'],
}

export function calendar(month: string): StudyCalendarData {
  const studiedDates = STUDIED[month] ?? []
  return {
    month,
    today: '2026-12-05',
    studiedDates,
    studiedDays: studiedDates.length,
    totalDays: DAYS_IN_MONTH[month] ?? 30,
  }
}

/** Backend giả của API Tổng quan; `calendarMonths` ghi lại `month` của từng lời gọi lịch (`null` khi bỏ trống). */
export function dashboardHandlers(data: Dashboard = dashboard()) {
  const calendarMonths: (string | null)[] = []
  return {
    calendarMonths,
    handlers: [
      http.get('/api/v1/dashboard', () => HttpResponse.json(data)),
      http.get('/api/v1/dashboard/calendar', ({ request }) => {
        const month = new URL(request.url).searchParams.get('month')
        calendarMonths.push(month)
        return HttpResponse.json(calendar(month ?? '2026-12'))
      }),
    ],
  }
}
