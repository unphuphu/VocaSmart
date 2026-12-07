import { vi } from 'vitest'

/**
 * Bản giả của Web Speech API và `HTMLAudioElement` cho Vitest (jsdom không có hoặc không phát được).
 * Gắn vào `window` bằng `vi.stubGlobal`; `vi.unstubAllGlobals()` trong `afterEach` để gỡ.
 */

export class FakeAudio {
  static instances: FakeAudio[] = []
  /** `true` ⇒ mọi file mp3 tải lỗi (kích hoạt dự phòng giọng trình duyệt). */
  static failLoading = false

  src = ''
  preload = ''
  preservesPitch = false
  playbackRate = 1
  defaultPlaybackRate = 1
  currentTime = 0
  paused = true
  onended: (() => void) | null = null
  onerror: (() => void) | null = null
  ontimeupdate: (() => void) | null = null
  readonly pause = vi.fn(() => {
    this.paused = true
  })

  constructor() {
    FakeAudio.instances.push(this)
  }

  play(): Promise<void> {
    if (FakeAudio.failLoading) {
      queueMicrotask(() => this.onerror?.())
      return Promise.reject(new DOMException('Failed to load', 'NotSupportedError'))
    }
    this.paused = false
    return Promise.resolve()
  }

  /** Giả lập phát hết file. */
  finish() {
    this.paused = true
    this.onended?.()
  }

  static reset() {
    FakeAudio.instances = []
    FakeAudio.failLoading = false
  }

  static last(): FakeAudio | undefined {
    return FakeAudio.instances.at(-1)
  }
}

export class FakeUtterance {
  lang = ''
  rate = 1
  voice: unknown = null
  onend: (() => void) | null = null
  onerror: ((event: { error: string }) => void) | null = null
  readonly text: string
  constructor(text: string) {
    this.text = text
  }
}

export function fakeSpeechSynthesis(voices: { lang: string; name: string }[] = []) {
  const spoken: FakeUtterance[] = []
  const synth = {
    spoken,
    speak: vi.fn((utterance: FakeUtterance) => {
      spoken.push(utterance)
    }),
    cancel: vi.fn(),
    getVoices: () => voices,
  }
  return synth
}

type Handler = (() => void) | null

export class FakeRecognition {
  static instances: FakeRecognition[] = []
  lang = ''
  continuous = true
  interimResults = true
  maxAlternatives = 0
  onaudiostart: Handler = null
  onspeechstart: Handler = null
  onspeechend: Handler = null
  onresult: ((event: unknown) => void) | null = null
  onerror: ((event: { error: string }) => void) | null = null
  onend: Handler = null
  readonly start = vi.fn()
  readonly stop = vi.fn(() => this.onend?.())
  readonly abort = vi.fn(() => {
    this.onerror?.({ error: 'aborted' })
    this.onend?.()
  })

  constructor() {
    FakeRecognition.instances.push(this)
  }

  /** Giả lập một lượt nói: bắt đầu, kết quả cuối, hết giọng, kết thúc. */
  say(transcript: string) {
    this.onaudiostart?.()
    this.onspeechstart?.()
    this.onresult?.({ resultIndex: 0, results: [Object.assign([{ transcript }], { isFinal: true })] })
    this.onspeechend?.()
    this.onend?.()
  }

  fail(error: string) {
    this.onerror?.({ error })
    this.onend?.()
  }

  static reset() {
    FakeRecognition.instances = []
  }

  static last(): FakeRecognition | undefined {
    return FakeRecognition.instances.at(-1)
  }
}
