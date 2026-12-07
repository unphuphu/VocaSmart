import type { ShadowingTopic } from '@/features/shadowing/api'
import type { RecognitionErrorCode } from '@/lib/speech'

/** Định dạng thời lượng `mm:ss`, làm tròn tới giây. */
export function formatDuration(ms: number): string {
  const total = Math.max(0, Math.round(ms / 1000))
  const minutes = Math.floor(total / 60)
  const seconds = total % 60
  return `${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}`
}

const percent = (value: number) => `${value}%`

/** Chữ của màn Shadowing (theo shadowing.html; bỏ điểm Ngữ điệu theo kiến trúc 9.8 #4, PRD 4.8). */
export const shadowingMessages = {
  title: 'Shadowing',
  subtitle: 'Luyện nghe và nói nhại lại giọng bản xứ theo từng câu',
  topicsLabel: 'Chủ đề Shadowing',
  topic: {
    OFFICE: 'Giao tiếp công sở',
    IELTS: 'IELTS Speaking',
    DAILY: 'Hội thoại hàng ngày',
  } satisfies Record<ShadowingTopic, string>,
  loadingLessons: 'Đang tải bài luyện…',
  loadingLesson: 'Đang tải bài luyện…',
  emptyTopicTitle: 'Chủ đề này chưa có bài luyện',
  emptyTopicDescription: 'Hãy chọn một chủ đề khác để bắt đầu luyện nói.',
  emptyLessonTitle: 'Bài luyện chưa có câu nào',
  emptyLessonDescription: 'Hãy chọn một bài luyện khác.',
  accent: (accent: string) => (accent === 'en-US' ? 'Giọng Mỹ' : accent),
  speedName: (rate: number) => (rate < 1 ? 'Tốc độ chậm' : rate > 1 ? 'Tốc độ nhanh' : 'Tốc độ chuẩn'),
  sentenceCount: (count: number) => `${count} câu`,
  speedGroup: 'Tốc độ phát',
  speed: (rate: number) => `${rate === 1 ? '1.0' : String(rate)}x`,
  play: 'Phát bài',
  pause: 'Tạm dừng',
  time: (elapsed: string, total: string) => `${elapsed} / ${total}`,
  timeLabel: (elapsed: string, total: string) => `Đã phát ${elapsed} trên ${total}`,
  fallbackVoice: 'Không tải được âm thanh mẫu, đang dùng giọng đọc của trình duyệt.',
  playbackFailed: 'Trình duyệt không phát được âm thanh của bài này.',
  transcript: 'Bản chép lời (Transcript)',
  hideMeaning: 'Ẩn nghĩa tiếng Việt',
  showMeaning: 'Hiện nghĩa tiếng Việt',
  sentenceNumber: (position: number) => `Câu ${position}`,
  nowPlaying: 'Đang phát',
  selected: 'Đang chọn',
  sentenceScore: (total: number) => `Tổng ${percent(total)}`,
  quoted: (text: string) => `"${text}"`,
  record: 'Ghi âm nhại lại',
  recording: 'Đang ghi âm...',
  stopRecording: 'Dừng ghi âm',
  recordFor: (position: number) => `Ghi âm nhại lại câu ${position}`,
  stopRecordingFor: (position: number) => `Dừng ghi âm câu ${position}`,
  recordingStatus: (position: number) => `Đang ghi âm. Hãy đọc to câu ${position}.`,
  unsupported:
    'Trình duyệt này chưa hỗ trợ ghi âm và chấm điểm. Hãy dùng Chrome hoặc Edge; bạn vẫn nghe được bài luyện.',
  recognitionError: {
    unsupported:
      'Trình duyệt này chưa hỗ trợ ghi âm và chấm điểm. Hãy dùng Chrome hoặc Edge; bạn vẫn nghe được bài luyện.',
    'not-allowed':
      'Bạn đã chặn quyền dùng micro. Hãy cho phép micro trong cài đặt trình duyệt để ghi âm; bạn vẫn nghe được bài luyện.',
    'audio-capture': 'Không tìm thấy micro. Hãy kiểm tra micro rồi thử lại; bạn vẫn nghe được bài luyện.',
    'no-speech': 'Chưa nghe thấy giọng nói. Hãy nói to, rõ hơn rồi thử lại.',
    network: 'Không kết nối được dịch vụ nhận dạng giọng nói của trình duyệt. Hãy thử lại.',
    aborted: 'Đã dừng ghi âm.',
    failed: 'Chưa nhận dạng được giọng nói. Hãy thử lại.',
  } satisfies Record<RecognitionErrorCode, string>,
  privacy: {
    title: 'Trước khi ghi âm',
    description:
      'Âm thanh bạn nói được xử lý bởi dịch vụ nhận dạng giọng nói của trình duyệt (Google hoặc Microsoft). Voca Smart không lưu bản ghi âm, chỉ lưu điểm.',
    confirm: 'Đã hiểu, ghi âm',
  },
  score: {
    title: 'Đánh giá phát âm',
    forSentence: (position: number) => `Câu ${position}`,
    pronunciation: 'Phát âm',
    speed: 'Tốc độ',
    total: 'Tổng',
    percent,
    empty: 'Chọn một câu, nghe mẫu rồi bấm "Ghi âm nhại lại" để nhận điểm.',
    notPracticed: (position: number) => `Câu ${position} chưa luyện. Bấm "Ghi âm nhại lại" để nhận điểm.`,
    heard: 'Bạn đã nói:',
    announce: (position: number, p: number, s: number, t: number) =>
      `Điểm câu ${position}: Phát âm ${p}%, Tốc độ ${s}%, Tổng ${t}%.`,
    practiced: (done: number, total: number) => `Đã luyện ${done}/${total} câu`,
    complete: 'Hoàn thành bài',
    completeHint: 'Luyện ít nhất một câu để lưu điểm bài.',
    saved: 'Đã lưu điểm bài luyện.',
    lastAttempt: 'Lần luyện gần nhất',
    attemptSummary: (p: number, s: number, t: number, count: number) =>
      `Phát âm ${p}% • Tốc độ ${s}% • Tổng ${t}% (${count} câu)`,
  },
  others: {
    title: 'Bài luyện khác',
    count: (count: number) => `${count} bài`,
    current: 'Đang luyện',
    lastScore: (total: number) => `Lần gần nhất ${total}%`,
  },
}
