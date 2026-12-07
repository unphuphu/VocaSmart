/** Bọc Web Speech API và trình phát câu mẫu để component không gọi API trình duyệt trực tiếp (dễ mock trong Vitest). */
export { pickEnglishVoice, speak, speakText, speechSupported, SpeechUnsupportedError } from '@/lib/speech/synthesis'
export {
  isAbortError,
  playSentence,
  type PlayableSentence,
  type PlaybackSource,
  type SentencePlayback,
} from '@/lib/speech/sentencePlayer'
export {
  RecognitionError,
  recognitionSupported,
  startRecognition,
  type RecognitionErrorCode,
  type RecognitionOutcome,
  type RecognitionSession,
} from '@/lib/speech/recognition'
