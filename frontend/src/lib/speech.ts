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
