/**
 * Bọc `SpeechRecognition` của trình duyệt (chỉ Chrome và Edge có, PRD 6.1) cho Shadowing (kiến trúc mục 9.5).
 * Không dùng `MediaRecorder`, không lưu âm thanh: chỉ nhận về văn bản và thời gian nói.
 */

/** Phần tối thiểu của Web Speech API mà màn Shadowing dùng (lib DOM của TypeScript chưa có kiểu này). */
interface RecognitionAlternative {
  transcript: string
}
interface RecognitionResult {
  readonly isFinal: boolean
  readonly length: number
  [index: number]: RecognitionAlternative
}
interface RecognitionResultEvent {
  readonly resultIndex: number
  readonly results: { readonly length: number; [index: number]: RecognitionResult }
}
interface RecognitionErrorEvent {
  readonly error: string
}
export interface SpeechRecognitionLike {
  lang: string
  continuous: boolean
  interimResults: boolean
  maxAlternatives: number
  onaudiostart: (() => void) | null
  onspeechstart: (() => void) | null
  onspeechend: (() => void) | null
  onresult: ((event: RecognitionResultEvent) => void) | null
  onerror: ((event: RecognitionErrorEvent) => void) | null
  onend: (() => void) | null
  start(): void
  stop(): void
  abort(): void
}
type SpeechRecognitionConstructor = new () => SpeechRecognitionLike

function recognitionConstructor(): SpeechRecognitionConstructor | undefined {
  if (typeof window === 'undefined') return undefined
  const candidates = window as unknown as {
    SpeechRecognition?: SpeechRecognitionConstructor
    webkitSpeechRecognition?: SpeechRecognitionConstructor
  }
  return candidates.SpeechRecognition ?? candidates.webkitSpeechRecognition
}

/** Trình duyệt có nhận dạng giọng nói không (Chrome, Edge có; Firefox, Safari và jsdom không). */
export function recognitionSupported(): boolean {
  return recognitionConstructor() !== undefined
}

/**
 * - `unsupported`: trình duyệt không có `SpeechRecognition`.
 * - `not-allowed`: người dùng hoặc trình duyệt chặn micro.
 * - `audio-capture`: không có micro.
 * - `no-speech`: không nghe thấy gì.
 * - `network`: không gọi được dịch vụ nhận dạng của trình duyệt.
 * - `aborted`: bên gọi hủy.
 * - `failed`: lỗi khác.
 */
export type RecognitionErrorCode = 'unsupported' | 'not-allowed' | 'audio-capture' | 'no-speech' | 'network' | 'aborted' | 'failed'

export class RecognitionError extends Error {
  readonly code: RecognitionErrorCode
  constructor(code: RecognitionErrorCode) {
    super(`Speech recognition failed: ${code}`)
    this.name = 'RecognitionError'
    this.code = code
  }
}

function toErrorCode(error: string): RecognitionErrorCode {
  switch (error) {
    case 'not-allowed':
    case 'service-not-allowed':
      return 'not-allowed'
    case 'audio-capture':
    case 'no-speech':
    case 'network':
    case 'aborted':
      return error
    default:
      return 'failed'
  }
}

export interface RecognitionOutcome {
  /** Văn bản nhận dạng được (đã ghép các đoạn cuối). */
  transcript: string
  /** Thời gian nói (ms): từ lúc bắt đầu nghe thấy giọng tới lúc hết giọng. */
  spokenMs: number
}

export interface RecognitionSession {
  /** Nhận dạng xong ⇒ resolve; lỗi, không nghe thấy gì hoặc bị hủy ⇒ reject `RecognitionError`. */
  result: Promise<RecognitionOutcome>
  /** Dừng nghe và chấm phần đã nói. */
  stop: () => void
  /** Hủy, không chấm. */
  abort: () => void
}

export interface RecognitionOptions {
  lang?: string
  /** Đồng hồ đo thời gian nói; test truyền đồng hồ giả. */
  now?: () => number
}

/**
 * Nghe một lượt nói (một câu). Trình duyệt tự xin quyền micro ở lần đầu. Thời gian nói đo từ `speechstart` tới
 * `speechend`; thiếu sự kiện nào thì dùng lúc bắt đầu nhận âm thanh hoặc lúc có kết quả cuối thay thế.
 */
export function startRecognition({ lang = 'en-US', now = () => performance.now() }: RecognitionOptions = {}): RecognitionSession {
  const Recognition = recognitionConstructor()
  if (!Recognition) {
    return { result: Promise.reject(new RecognitionError('unsupported')), stop: () => {}, abort: () => {} }
  }
  const recognition = new Recognition()
  recognition.lang = lang
  recognition.continuous = false
  recognition.interimResults = false
  recognition.maxAlternatives = 1

  const startedAt = now()
  let audioStartAt: number | undefined
  let speechStartAt: number | undefined
  let speechEndAt: number | undefined
  let lastResultAt: number | undefined
  let errorCode: RecognitionErrorCode | undefined
  const finals: string[] = []

  const result = new Promise<RecognitionOutcome>((resolve, reject) => {
    recognition.onaudiostart = () => {
      audioStartAt = now()
    }
    recognition.onspeechstart = () => {
      speechStartAt = now()
    }
    recognition.onspeechend = () => {
      speechEndAt = now()
    }
    recognition.onresult = (event) => {
      lastResultAt = now()
      for (let i = event.resultIndex; i < event.results.length; i++) {
        const item = event.results[i]
        if (item?.isFinal && item[0]) finals.push(item[0].transcript)
      }
    }
    recognition.onerror = (event) => {
      errorCode ??= toErrorCode(event.error)
    }
    recognition.onend = () => {
      const endedAt = now()
      const transcript = finals.join(' ').replace(/\s+/g, ' ').trim()
      if (errorCode && !(errorCode === 'no-speech' && transcript)) {
        reject(new RecognitionError(errorCode))
        return
      }
      if (!transcript) {
        reject(new RecognitionError('no-speech'))
        return
      }
      const from = speechStartAt ?? audioStartAt ?? startedAt
      const to = speechEndAt ?? lastResultAt ?? endedAt
      resolve({ transcript, spokenMs: Math.max(0, to - from) })
    }
  })

  try {
    recognition.start()
  } catch {
    return { result: Promise.reject(new RecognitionError('failed')), stop: () => {}, abort: () => {} }
  }

  return {
    result,
    stop: () => recognition.stop(),
    abort: () => {
      errorCode = 'aborted'
      recognition.abort()
    },
  }
}
