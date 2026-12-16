import type { Me } from '@/features/auth/api'

export type FeatureKey = keyof NonNullable<Me['features']>

export interface NavItem {
  to: string
  label: string
  icon: string
  /** Mục v1.1: chỉ là liên kết khi tính năng bật (`/auth/me` → `features`). */
  feature?: FeatureKey
}

/** 7 mục của Sidebar theo dashboard.html (kiến trúc mục 9.2, 9.6), thêm *Bài học* của Phase 9 (PRD 4.12). */
export const NAV_ITEMS: NavItem[] = [
  { to: '/', label: 'Tổng quan', icon: 'dashboard' },
  { to: '/lessons', label: 'Bài học', icon: 'school' },
  { to: '/categories', label: 'Danh mục từ mới', icon: 'folder_open' },
  { to: '/review', label: 'Kiểm tra & Flashcard', icon: 'style' },
  { to: '/grammar', label: 'Ngữ pháp tiếng Anh', icon: 'menu_book' },
  { to: '/translate', label: 'Dịch tiếng Anh', icon: 'translate', feature: 'translation' },
  { to: '/shadowing', label: 'Shadowing', icon: 'graphic_eq', feature: 'shadowing' },
  { to: '/chat', label: 'Chat AI', icon: 'forum', feature: 'chat' },
]

export function isFeatureEnabled(me: Me | undefined, feature: FeatureKey): boolean {
  return me?.features?.[feature] === true
}
