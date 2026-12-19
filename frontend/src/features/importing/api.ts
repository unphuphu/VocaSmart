import { apiRequest } from '@/lib/api/client'

/**
 * API nhập bài học (docs/API_DESCRIPTION.md mục 12, kiến trúc mục 5.3a). Kiểu viết tay theo DTO backend
 * (`importing.dto`); chạy `npm run gen:api` với backend `dev` để đối chiếu với `schema.d.ts`.
 */

export type RowStatus = 'NEW' | 'WARNING' | 'DUPLICATE' | 'ERROR'

export type ImportIssueCode =
  | 'NOT_JSON'
  | 'FORMAT_INVALID'
  | 'VERSION_UNSUPPORTED'
  | 'SESSION_REQUIRED'
  | 'SESSION_OUT_OF_RANGE'
  | 'EMPTY_FILE'
  | 'TOO_MANY_TOPICS'
  | 'TOO_MANY_WORDS'
  | 'TOO_MANY_GRAMMAR'
  | 'LEGACY_FORMAT'
  | 'DATE_INVALID'
  | 'DATE_RANGE_INVALID'
  | 'SOURCE_TRUNCATED'
  | 'TENSE_UNKNOWN'
  | 'TOPIC_NAME_REQUIRED'
  | 'TOPIC_NAME_TOO_LONG'
  | 'TOPIC_DESCRIPTION_TOO_LONG'
  | 'REQUIRED'
  | 'TOO_LONG'
  | 'TOPIC_INVALID'
  | 'DUPLICATE_IN_FILE'
  | 'DUPLICATE_EXISTING'
  | 'DUPLICATE_SYSTEM_TENSE'
  | 'MEANING_HAS_PARENTHESES'
  | 'MEANING_PARENTHESES_REMOVED'
  | 'PART_OF_SPEECH_UNKNOWN'
  | 'TITLE_MISSING_ENGLISH'
  | 'DETAILS_NO_EXAMPLES'
  | 'DETAILS_EXAMPLE_WITHOUT_MEANING'

export interface ImportIssue {
  code: ImportIssueCode
  field: string | null
}

export interface ImportOptions {
  stripMeaningParentheses: boolean
  updateExistingWords: boolean
  /** Tên chủ đề ⇒ id danh mục có sẵn. */
  topicCategories: Record<string, string>
}

export interface ImportRequest {
  content: string
  options: ImportOptions
}

export interface PreviewWord {
  index: number
  status: RowStatus
  issues: ImportIssue[]
  term: string
  partOfSpeech: string | null
  meaning: string
  example: string | null
  exampleMeaning: string | null
}

export interface PreviewTopic {
  name: string
  description: string | null
  issues: ImportIssue[]
  /** `null` ⇒ sẽ tạo danh mục mới tên `categoryName`. */
  categoryId: string | null
  categoryName: string
  words: PreviewWord[]
}

export interface PreviewRule {
  index: number
  status: RowStatus
  issues: ImportIssue[]
  title: string
  formula: string
  description: string
  example: string
  details: string | null
  matchedTense: string | null
}

export interface ImportSummary {
  words: number
  grammar: number
  newRows: number
  warningRows: number
  duplicateRows: number
  errorRows: number
  importable: number
  newCategories: number
}

export interface ImportPreview {
  fileValid: boolean
  fileIssues: ImportIssue[]
  session: number | null
  studiedFrom: string | null
  studiedTo: string | null
  source: string | null
  alreadyImportedAt: string | null
  lessonExists: boolean
  topics: PreviewTopic[]
  grammar: PreviewRule[]
  tenses: string[]
  summary: ImportSummary
}

export interface ImportResult {
  importId: string
  session: number
  wordsCreated: number
  wordsUpdated: number
  grammarCreated: number
  skipped: number
  tensesLinked: number
  /** Bài tập soạn sẵn (trường `exercises` của file) đã thêm vào buổi. */
  exercisesCreated: number
}

export interface ImportBatch {
  id: string
  session: number | null
  source: string | null
  wordsCreated: number
  wordsUpdated: number
  grammarCreated: number
  skipped: number
  createdAt: string
}

export interface ImportBatchPage {
  items: ImportBatch[]
  page: number
  size: number
  totalItems: number
  totalPages: number
}

export interface UndoResult {
  deletedWords: number
  deletedGrammar: number
  lessonDeleted: boolean
}

const BASE = '/imports'

export function previewImport(body: ImportRequest): Promise<ImportPreview> {
  return apiRequest<ImportPreview>(`${BASE}/preview`, { method: 'POST', body })
}

export function commitImport(body: ImportRequest): Promise<ImportResult> {
  return apiRequest<ImportResult>(BASE, { method: 'POST', body })
}

export function fetchImportHistory(signal?: AbortSignal): Promise<ImportBatchPage> {
  return apiRequest<ImportBatchPage>(`${BASE}?size=10`, { signal })
}

export function undoImport(id: string): Promise<UndoResult> {
  return apiRequest<UndoResult>(`${BASE}/${encodeURIComponent(id)}`, { method: 'DELETE' })
}

/** Số dòng sẽ ghi nếu nhập ngay: Mới + Cảnh báo, cộng từ trùng khi chọn cập nhật nghĩa. */
export function importableCount(preview: ImportPreview, updateExisting: boolean): number {
  if (!updateExisting) return preview.summary.importable
  const existing = preview.topics
    .flatMap((topic) => topic.words)
    .filter((word) => word.issues.some((issue) => issue.code === 'DUPLICATE_EXISTING')).length
  return preview.summary.importable + existing
}
