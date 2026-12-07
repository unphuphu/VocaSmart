import { useCallback, useEffect, useRef, useState } from 'react'

import {
  RecognitionError,
  recognitionSupported,
  startRecognition,
  type RecognitionErrorCode,
  type RecognitionOutcome,
  type RecognitionSession,
} from '@/lib/speech'

/** Ghi một lượt nói bằng `SpeechRecognition` (qua `lib/speech`). Lỗi `aborted` (do bên gọi hủy) không báo. */
export function useRecorder() {
  const [recording, setRecording] = useState(false)
  const [error, setError] = useState<RecognitionErrorCode | null>(null)
  const sessionRef = useRef<RecognitionSession | null>(null)
  const [supported] = useState(recognitionSupported)

  useEffect(() => () => sessionRef.current?.abort(), [])

  const record = useCallback(async (): Promise<RecognitionOutcome | null> => {
    sessionRef.current?.abort()
    setError(null)
    setRecording(true)
    const session = startRecognition()
    sessionRef.current = session
    try {
      return await session.result
    } catch (failure) {
      const code = failure instanceof RecognitionError ? failure.code : 'failed'
      if (sessionRef.current === session && code !== 'aborted') setError(code)
      return null
    } finally {
      if (sessionRef.current === session) {
        sessionRef.current = null
        setRecording(false)
      }
    }
  }, [])

  /** Dừng nghe và chấm phần đã nói. */
  const stop = useCallback(() => sessionRef.current?.stop(), [])

  /** Hủy lượt đang ghi, không chấm (ví dụ chọn câu khác giữa chừng). */
  const cancel = useCallback(() => {
    const session = sessionRef.current
    sessionRef.current = null
    session?.abort()
    setRecording(false)
  }, [])

  return { supported, recording, error, record, stop, cancel }
}
