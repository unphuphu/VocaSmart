import { apiRequest } from '@/lib/api/client'
import type { components } from '@/lib/api/schema'

type Schemas = components['schemas']

export type GrammarKind = NonNullable<Schemas['GrammarTopicResponse']['kind']>
export type GrammarStatus = NonNullable<Schemas['GrammarTopicResponse']['status']>

/** Backend luôn trả đủ trường; OpenAPI sinh ra để tùy chọn nên ép lại cho chặt. */
export type GrammarTopic = Omit<Required<Schemas['GrammarTopicResponse']>, 'titleEn' | 'exampleVi' | 'details'> & {
  titleEn: string | null
  exampleVi: string | null
  /** Bài học chi tiết: chỉ thì hệ thống có, và chỉ API chi tiết trả về; còn lại `null`. */
  details: string | null
}

export interface GrammarList {
  items: GrammarTopic[]
  counts: Required<Schemas['GrammarTabCounts']>
}

export function fetchGrammarList(kind: GrammarKind, signal?: AbortSignal): Promise<GrammarList> {
  return apiRequest<GrammarList>(`/grammar?kind=${kind}`, { signal })
}

export function fetchGrammarTopic(id: string, signal?: AbortSignal): Promise<GrammarTopic> {
  return apiRequest<GrammarTopic>(`/grammar/${encodeURIComponent(id)}`, { signal })
}

export function updateGrammarProgress(id: string, status: GrammarStatus): Promise<GrammarTopic> {
  return apiRequest<GrammarTopic>(`/grammar/${encodeURIComponent(id)}/progress`, {
    method: 'PUT',
    body: { status } satisfies Schemas['GrammarProgressRequest'],
  })
}

export type GrammarRequest = Schemas['GrammarRequest']

export function createGrammarTopic(body: GrammarRequest): Promise<GrammarTopic> {
  return apiRequest<GrammarTopic>('/grammar', { method: 'POST', body })
}

export function updateGrammarTopic(id: string, body: GrammarRequest): Promise<GrammarTopic> {
  return apiRequest<GrammarTopic>(`/grammar/${encodeURIComponent(id)}`, { method: 'PUT', body })
}

export function deleteGrammarTopic(id: string): Promise<void> {
  return apiRequest<void>(`/grammar/${encodeURIComponent(id)}`, { method: 'DELETE' })
}
