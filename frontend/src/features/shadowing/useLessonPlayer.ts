import { useCallback, useEffect, useRef, useState } from 'react'

import type { ShadowingSentence } from '@/features/shadowing/api'
import { isAbortError, playSentence, type SentencePlayback } from '@/lib/speech'

/**
 * Trình phát Shadowing (kiến trúc mục 9.5, Q50): phát từng câu, tự sang câu sau và làm nổi câu đang phát.
 * `play(from, false)` chỉ phát một câu (bấm vào một câu trong bản chép lời). Tạm dừng rồi phát lại thì phát lại từ
 * đầu câu đang chọn. Đổi tốc độ khi đang phát áp dụng ngay cho mp3.
 */
export function useLessonPlayer(sentences: ShadowingSentence[], speed: number) {
  const [activeIndex, setActiveIndex] = useState(0)
  const [playing, setPlaying] = useState(false)
  /** Vị trí trong câu đang phát (ms của file ở 1.0x). */
  const [positionMs, setPositionMs] = useState(0)
  /** Đã phát hết bài: bấm phát lần nữa thì phát lại từ câu đầu. */
  const [finished, setFinished] = useState(false)
  const [usedFallback, setUsedFallback] = useState(false)
  const [failed, setFailed] = useState(false)
  const controllerRef = useRef<AbortController | null>(null)
  const playbackRef = useRef<SentencePlayback | null>(null)
  const speedRef = useRef(speed)

  useEffect(() => {
    speedRef.current = speed
    playbackRef.current?.setRate(speed)
  }, [speed])

  const stop = useCallback(() => {
    controllerRef.current?.abort()
    controllerRef.current = null
    playbackRef.current = null
    setPlaying(false)
  }, [])

  // Rời trang hoặc đổi bài (component được dựng lại theo `key`) thì dừng phát.
  useEffect(() => stop, [stop])

  const play = useCallback(
    async (from: number, continuous: boolean) => {
      controllerRef.current?.abort()
      const controller = new AbortController()
      controllerRef.current = controller
      setPlaying(true)
      setFinished(false)
      setFailed(false)
      try {
        for (let index = from; index < sentences.length; index++) {
          const sentence = sentences[index]!
          setActiveIndex(index)
          setPositionMs(0)
          const playback = playSentence(
            { audioUrl: sentence.audioUrl, text: sentence.textEn },
            {
              rate: speedRef.current,
              signal: controller.signal,
              onTime: setPositionMs,
              onFallback: () => setUsedFallback(true),
            },
          )
          playbackRef.current = playback
          await playback.done
          setPositionMs(sentence.durationMs)
          if (!continuous) break
          if (index === sentences.length - 1) setFinished(true)
        }
      } catch (error) {
        if (isAbortError(error)) return
        setFailed(true)
      }
      if (controllerRef.current === controller) {
        controllerRef.current = null
        playbackRef.current = null
        setPlaying(false)
      }
    },
    [sentences],
  )

  const select = useCallback(
    (index: number) => {
      stop()
      setActiveIndex(index)
      setPositionMs(0)
      setFinished(false)
    },
    [stop],
  )

  const toggle = useCallback(() => {
    if (playing) {
      stop()
      setPositionMs(0)
      return
    }
    void play(finished ? 0 : activeIndex, true)
  }, [activeIndex, finished, play, playing, stop])

  const totalMs = sentences.reduce((sum, sentence) => sum + sentence.durationMs, 0)
  const beforeMs = sentences.slice(0, activeIndex).reduce((sum, sentence) => sum + sentence.durationMs, 0)
  const elapsedMs = Math.min(totalMs, beforeMs + positionMs)

  return {
    activeIndex,
    playing,
    usedFallback,
    failed,
    /** Thời gian đã phát và tổng thời lượng ở tốc độ hiện tại (kiến trúc mục 9.5: `duration_ms` chia cho tốc độ). */
    elapsedMs: elapsedMs / speed,
    totalMs: totalMs / speed,
    progress: totalMs > 0 ? elapsedMs / totalMs : 0,
    play,
    stop,
    select,
    toggle,
  }
}
