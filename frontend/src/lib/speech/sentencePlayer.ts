import { speakText } from '@/lib/speech/synthesis'

/** Nguồn đã phát câu: file mp3 mẫu hay giọng trình duyệt (dự phòng). */
export type PlaybackSource = 'audio' | 'synthesis'

export interface PlayableSentence {
  /** Đường dẫn mp3 mẫu; `null` ⇒ đọc bằng giọng trình duyệt. */
  audioUrl: string | null
  /** Câu tiếng Anh, dùng khi phải đọc bằng giọng trình duyệt. */
  text: string
}

export interface PlaySentenceOptions {
  rate: number
  signal: AbortSignal
  /** Vị trí đang phát trong file mp3 (ms, theo thời gian của file ở 1.0x). Giọng trình duyệt không báo. */
  onTime?: (ms: number) => void
  /** Gọi khi không phát được mp3 và chuyển sang giọng trình duyệt. */
  onFallback?: () => void
}

export interface SentencePlayback {
  /** Phát xong ⇒ resolve nguồn đã dùng. Bị hủy ⇒ reject `AbortError`. Cả hai nguồn đều lỗi ⇒ reject lỗi. */
  done: Promise<PlaybackSource>
  /** Đổi tốc độ khi đang phát: mp3 đổi ngay; giọng trình duyệt áp dụng từ câu sau. */
  setRate: (rate: number) => void
}

export function isAbortError(error: unknown): boolean {
  return error instanceof DOMException && error.name === 'AbortError'
}

function abortError(): DOMException {
  return new DOMException('Playback aborted', 'AbortError')
}

/**
 * Phát một file mp3 bằng `HTMLAudioElement`, tốc độ bằng `playbackRate` và giữ cao độ (`preservesPitch`).
 * Tải lỗi hoặc `play()` bị từ chối ⇒ reject để bên gọi chuyển sang giọng trình duyệt.
 */
function playAudio(
  url: string,
  { rate, signal, onTime }: PlaySentenceOptions,
  onElement: (audio: HTMLAudioElement) => void,
): Promise<void> {
  return new Promise<void>((resolve, reject) => {
    const audio = new Audio()
    audio.preload = 'auto'
    audio.preservesPitch = true
    audio.defaultPlaybackRate = rate
    audio.playbackRate = rate
    onElement(audio)
    const cleanup = () => {
      signal.removeEventListener('abort', onAbort)
      audio.onended = null
      audio.onerror = null
      audio.ontimeupdate = null
    }
    const onAbort = () => {
      cleanup()
      audio.pause()
      reject(abortError())
    }
    signal.addEventListener('abort', onAbort, { once: true })
    audio.ontimeupdate = () => onTime?.(audio.currentTime * 1000)
    audio.onended = () => {
      cleanup()
      resolve()
    }
    audio.onerror = () => {
      cleanup()
      reject(new Error(`Không tải được ${url}`))
    }
    audio.src = url
    audio.play().catch((error: unknown) => {
      if (signal.aborted) return
      cleanup()
      reject(error instanceof Error ? error : new Error(String(error)))
    })
  })
}

/**
 * Phát một câu Shadowing (kiến trúc mục 9.5, Q50): mp3 mẫu nếu có; `audioUrl` rỗng hoặc file lỗi thì đọc bằng
 * `speechSynthesis` với `rate` tương ứng.
 */
export function playSentence(sentence: PlayableSentence, options: PlaySentenceOptions): SentencePlayback {
  let rate = options.rate
  let audio: HTMLAudioElement | null = null

  const run = async (): Promise<PlaybackSource> => {
    if (options.signal.aborted) throw abortError()
    if (sentence.audioUrl) {
      try {
        await playAudio(sentence.audioUrl, { ...options, rate }, (element) => {
          audio = element
        })
        return 'audio'
      } catch (error) {
        if (isAbortError(error) || options.signal.aborted) throw abortError()
        audio = null
        options.onFallback?.()
      }
    } else {
      options.onFallback?.()
    }
    await speakText(sentence.text, { rate, signal: options.signal })
    return 'synthesis'
  }

  return {
    done: run(),
    setRate: (next) => {
      rate = next
      if (audio) {
        audio.defaultPlaybackRate = next
        audio.playbackRate = next
      }
    },
  }
}
