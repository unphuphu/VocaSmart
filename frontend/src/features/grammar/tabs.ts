import type { GrammarKind } from '@/features/grammar/api'

/** Giá trị `?tab=` của `/grammar` (kiến trúc mục 9.2) ứng với `kind` của API. */
export const TAB_PARAM: Record<GrammarKind, string> = { TENSE: 'tenses', CUSTOM: 'structures' }

export function parseTab(value: string | null): GrammarKind {
  return value === TAB_PARAM.CUSTOM ? 'CUSTOM' : 'TENSE'
}

export function listPath(kind: GrammarKind): string {
  return `/grammar?tab=${TAB_PARAM[kind]}`
}
