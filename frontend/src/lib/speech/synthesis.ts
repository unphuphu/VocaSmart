/** Trình duyệt có Web Speech API để đọc không (jsdom và một số trình duyệt không có). */
export function speechSupported(): boolean {
  return typeof window !== 'undefined' && 'speechSynthesis' in window && typeof SpeechSynthesisUtterance === 'function'
}

/** Đọc `text` bằng giọng `en-US` (kiến trúc mục 9.7), ưu tiên giọng `en-US` có sẵn trên máy. */
export function speak(text: string): void {
  if (!speechSupported()) return
  const synth = window.speechSynthesis
  synth.cancel()
  const utterance = new SpeechSynthesisUtterance(text)
  utterance.lang = 'en-US'
  const voice = synth.getVoices().find((v) => v.lang === 'en-US')
  if (voice) utterance.voice = voice
  synth.speak(utterance)
}

/** Giọng `en-US` cho Shadowing: ưu tiên giọng của Google hoặc Microsoft (kiến trúc mục 9.5), rồi giọng `en-US` bất kỳ. */
export function pickEnglishVoice(voices: SpeechSynthesisVoice[]): SpeechSynthesisVoice | undefined {
  const english = voices.filter((voice) => voice.lang.replace('_', '-') === 'en-US')
  return english.find((voice) => /google|microsoft/i.test(voice.name)) ?? english[0]
}

export class SpeechUnsupportedError extends Error {
  constructor() {
    super('speechSynthesis is not supported')
    this.name = 'SpeechUnsupportedError'
  }
}

function abortError(): DOMException {
  return new DOMException('Playback aborted', 'AbortError')
}

/**
 * Đọc `text` bằng giọng trình duyệt với tốc độ `rate`, xong thì resolve. `signal` hủy thì dừng đọc và reject
 * `AbortError`. Không hỗ trợ ⇒ reject `SpeechUnsupportedError`.
 */
export function speakText(text: string, { rate, signal }: { rate: number; signal: AbortSignal }): Promise<void> {
  if (!speechSupported()) return Promise.reject(new SpeechUnsupportedError())
  if (signal.aborted) return Promise.reject(abortError())
  const synth = window.speechSynthesis
  return new Promise<void>((resolve, reject) => {
    synth.cancel()
    const utterance = new SpeechSynthesisUtterance(text)
    utterance.lang = 'en-US'
    utterance.rate = rate
    const voice = pickEnglishVoice(synth.getVoices())
    if (voice) utterance.voice = voice
    const onAbort = () => {
      synth.cancel()
      reject(abortError())
    }
    signal.addEventListener('abort', onAbort, { once: true })
    utterance.onend = () => {
      signal.removeEventListener('abort', onAbort)
      resolve()
    }
    utterance.onerror = (event) => {
      signal.removeEventListener('abort', onAbort)
      reject(signal.aborted ? abortError() : new Error(`speechSynthesis error: ${event.error}`))
    }
    synth.speak(utterance)
  })
}
