#!/usr/bin/env node
// Tạo giọng đọc mẫu Shadowing (Task 38, kiến trúc 9.5 "Tạo âm thanh mẫu", Q50).
//
// Chạy một lần ở máy dev, không chạy trên CI hay Render:
//   cd frontend
//   node scripts/generate-shadowing-audio.mjs --dry-run                  # kiểm tra nội dung, không gọi mạng
//   node --env-file=../.env scripts/generate-shadowing-audio.mjs         # tạo mp3 + migration seed
//
// Việc script làm:
//   1. Đọc và kiểm tra database/content/shadowing-lessons.json.
//   2. Với mỗi câu, gọi Unreal Speech tạo mp3 vào public/audio/shadowing/<slug>/<nn>.mp3.
//      Câu đã có file và hash nội dung khớp manifest.json thì bỏ qua (chạy lại không tốn lượt).
//   3. Đọc header khung MP3 để tính duration_ms (không dùng thư viện).
//   4. Khi đủ file cho mọi câu, sinh database/migrations/V6__seed_shadowing.sql.
//
// Chỉ dùng thư viện chuẩn của Node 22 và fetch. Key đọc từ UNREAL_SPEECH_API_KEY, không bao giờ in ra.

import { createHash } from 'node:crypto';
import { existsSync } from 'node:fs';
import { mkdir, readFile, rename, writeFile } from 'node:fs/promises';
import path from 'node:path';
import { pathToFileURL } from 'node:url';

// ---------------------------------------------------------------------------
// Cấu hình Unreal Speech.
// CẦN XÁC NHẬN VỚI TÀI LIỆU CHÍNH THỨC KHI CHẠY LẦN ĐẦU (https://docs.unrealspeech.com):
// endpoint, tên trường trong body, tên giọng, giá trị Bitrate/Codec và giới hạn ký tự của /stream.
// Viết theo hiểu biết về API v8: POST /stream nhận JSON, trả thẳng audio/mpeg cho văn bản ngắn
// (tối đa khoảng 1.000 ký tự), xác thực bằng header "Authorization: Bearer <key>".
// ---------------------------------------------------------------------------
export const UNREAL_SPEECH_ENDPOINT = 'https://api.v8.unrealspeech.com/stream';
/** Giọng en-US. Tên giọng của v8, cần xác nhận lại danh sách giọng hiện có. */
export const VOICES = Object.freeze({ female: 'Sierra', male: 'Noah' });
export const BITRATE = '128k';
export const CODEC = 'libmp3lame';
export const SPEED = '0'; // 0 = tốc độ chuẩn (thang -1..1)
export const PITCH = '1'; // 1 = cao độ chuẩn
/** Giới hạn ký tự của /stream (cần xác nhận). Câu của ta tối đa 300 ký tự nên còn xa. */
export const STREAM_CHAR_LIMIT = 1000;
const REQUEST_GAP_MS = 400;
const MAX_ATTEMPTS = 3;

export const TOPICS = Object.freeze(['OFFICE', 'IELTS', 'DAILY']);
export const LESSON_COUNT = 9;
export const LESSONS_PER_TOPIC = 3;
export const MIN_SENTENCES = 4;
export const MAX_SENTENCES = 8;
export const MAX_TEXT_LENGTH = 300; // shadowing_sentence.text_en / text_vi varchar(300)
export const MAX_TITLE_LENGTH = 120; // shadowing_lesson.title varchar(120)
export const ACCENT = 'en-US';
const SLUG_PATTERN = /^[a-z0-9]+(?:-[a-z0-9]+)*$/;

const FRONTEND_DIR = path.resolve(import.meta.dirname, '..');
const REPO_DIR = path.resolve(FRONTEND_DIR, '..');
const CONTENT_FILE = path.join(REPO_DIR, 'database', 'content', 'shadowing-lessons.json');
const AUDIO_DIR = path.join(FRONTEND_DIR, 'public', 'audio', 'shadowing');
const MANIFEST_FILE = path.join(AUDIO_DIR, 'manifest.json');
const MIGRATIONS_DIR = path.join(REPO_DIR, 'database', 'migrations');
/** Số migration là số tạm (PLAN Task 38); đổi bằng --migration=V7__seed_shadowing.sql nếu trùng. */
const DEFAULT_MIGRATION_FILE = 'V6__seed_shadowing.sql';

// ---------------------------------------------------------------------------
// Hàm thuần: kiểm tra nội dung
// ---------------------------------------------------------------------------

/**
 * Kiểm tra nội dung bài luyện. Trả về { errors, warnings }; errors rỗng nghĩa là hợp lệ.
 * warnings chỉ để người soạn xem lại (ví dụ câu quá ngắn/dài để nhại lại), không chặn chạy.
 */
export function validateContent(content) {
  const errors = [];
  const warnings = [];
  const lessons = content?.lessons;
  if (!Array.isArray(lessons)) {
    return { errors: ['Thiếu mảng "lessons".'], warnings };
  }
  if (lessons.length !== LESSON_COUNT) {
    errors.push(`Cần đúng ${LESSON_COUNT} bài, đang có ${lessons.length}.`);
  }

  const slugs = new Set();
  const topicOrders = new Set();
  const perTopic = new Map();

  lessons.forEach((lesson, i) => {
    const where = `Bài #${i + 1}${typeof lesson?.slug === 'string' ? ` (${lesson.slug})` : ''}`;
    if (lesson === null || typeof lesson !== 'object') {
      errors.push(`${where}: không phải object.`);
      return;
    }
    if (typeof lesson.slug !== 'string' || !SLUG_PATTERN.test(lesson.slug)) {
      errors.push(`${where}: slug phải gồm chữ thường, số và dấu gạch ngang.`);
    } else if (slugs.has(lesson.slug)) {
      errors.push(`${where}: slug bị trùng.`);
    } else {
      slugs.add(lesson.slug);
    }
    if (!TOPICS.includes(lesson.topic)) {
      errors.push(`${where}: topic phải là một trong ${TOPICS.join(', ')}.`);
    } else {
      perTopic.set(lesson.topic, (perTopic.get(lesson.topic) ?? 0) + 1);
    }
    checkText(errors, `${where}: title`, lesson.title, MAX_TITLE_LENGTH);
    if (!Number.isInteger(lesson.sortOrder) || lesson.sortOrder < 1) {
      errors.push(`${where}: sortOrder phải là số nguyên >= 1.`);
    } else if (TOPICS.includes(lesson.topic)) {
      const key = `${lesson.topic}#${lesson.sortOrder}`;
      if (topicOrders.has(key)) errors.push(`${where}: sortOrder ${lesson.sortOrder} bị trùng trong chủ đề ${lesson.topic}.`);
      topicOrders.add(key);
    }
    if (!Object.hasOwn(VOICES, lesson.voice)) {
      errors.push(`${where}: voice phải là một trong ${Object.keys(VOICES).join(', ')}.`);
    }

    const sentences = lesson.sentences;
    if (!Array.isArray(sentences)) {
      errors.push(`${where}: thiếu mảng sentences.`);
      return;
    }
    if (sentences.length < MIN_SENTENCES || sentences.length > MAX_SENTENCES) {
      errors.push(`${where}: cần ${MIN_SENTENCES}–${MAX_SENTENCES} câu, đang có ${sentences.length}.`);
    }
    sentences.forEach((s, j) => {
      const sw = `${where}, câu #${j + 1}`;
      if (s?.position !== j + 1) {
        errors.push(`${sw}: position phải là ${j + 1} (liên tục từ 1).`);
      }
      checkText(errors, `${sw}: textEn`, s?.textEn, MAX_TEXT_LENGTH);
      checkText(errors, `${sw}: textVi`, s?.textVi, MAX_TEXT_LENGTH);
      if (typeof s?.textEn === 'string') {
        const words = s.textEn.trim().split(/\s+/).length;
        if (words < 6 || words > 22) warnings.push(`${sw}: textEn có ${words} từ (nên 8–20 từ để nhại lại).`);
        if (s.textEn.length > STREAM_CHAR_LIMIT) errors.push(`${sw}: textEn vượt giới hạn ${STREAM_CHAR_LIMIT} ký tự của /stream.`);
      }
    });
  });

  for (const topic of TOPICS) {
    const n = perTopic.get(topic) ?? 0;
    if (n !== LESSONS_PER_TOPIC) errors.push(`Chủ đề ${topic} cần ${LESSONS_PER_TOPIC} bài, đang có ${n}.`);
  }
  return { errors, warnings };
}

function checkText(errors, label, value, max) {
  if (typeof value !== 'string' || value.trim() === '') {
    errors.push(`${label} không được rỗng.`);
    return;
  }
  if (value !== value.trim()) errors.push(`${label} có khoảng trắng thừa ở đầu hoặc cuối.`);
  if (value.length > max) errors.push(`${label} dài ${value.length} ký tự, tối đa ${max}.`);
  if ([...value].some((ch) => ch.charCodeAt(0) < 0x20 || ch.charCodeAt(0) === 0x7f)) {
    errors.push(`${label} chứa ký tự điều khiển.`);
  }
}

/** Số ký tự tiếng Anh sẽ gửi Unreal Speech (để ước tính hạn mức). */
export function countCharacters(content) {
  return content.lessons.reduce((sum, l) => sum + l.sentences.reduce((s, x) => s + x.textEn.length, 0), 0);
}

/** Đường dẫn tương đối của file âm thanh, cũng là audio_url (ghép với "/audio/shadowing/"). */
export function audioRelativePath(slug, position) {
  return `${slug}/${String(position).padStart(2, '0')}.mp3`;
}

export function audioUrl(slug, position) {
  return `/audio/shadowing/${audioRelativePath(slug, position)}`;
}

/** Hash mọi thứ ảnh hưởng tới file âm thanh; đổi câu, giọng hay cấu hình thì tạo lại. */
export function contentHash(textEn, voiceId) {
  const payload = JSON.stringify({ endpoint: UNREAL_SPEECH_ENDPOINT, textEn, voiceId, bitrate: BITRATE, codec: CODEC, speed: SPEED, pitch: PITCH });
  return createHash('sha256').update(payload).digest('hex');
}

// ---------------------------------------------------------------------------
// Hàm thuần: SQL
// ---------------------------------------------------------------------------

/** Chuỗi SQL chuẩn (standard_conforming_strings = on): bọc nháy đơn, nhân đôi dấu '. */
export function sqlString(value) {
  if (typeof value !== 'string') throw new TypeError('sqlString chỉ nhận chuỗi');
  if (value.includes('\u0000')) throw new Error('Chuỗi SQL không được chứa ký tự NUL');
  return `'${value.replaceAll("'", "''")}'`;
}

function sqlInt(value) {
  if (!Number.isSafeInteger(value)) throw new TypeError(`Không phải số nguyên: ${value}`);
  return String(value);
}

/**
 * Sinh migration seed. durations: Map "slug/nn.mp3" -> duration_ms.
 * Kết quả chỉ phụ thuộc nội dung và durations (không có thời điểm), nên chạy lại cho cùng kết quả.
 */
export function buildSeedSql(content, durations) {
  const lessons = [...content.lessons].sort(
    (a, b) => TOPICS.indexOf(a.topic) - TOPICS.indexOf(b.topic) || a.sortOrder - b.sortOrder,
  );
  const lessonRows = lessons.map(
    (l) => `    (gen_random_uuid(), ${sqlString(l.topic)}, ${sqlString(l.title)}, ${sqlString(ACCENT)}, ${sqlInt(l.sortOrder)})`,
  );
  const sentenceRows = [];
  for (const l of lessons) {
    for (const s of l.sentences) {
      const rel = audioRelativePath(l.slug, s.position);
      const duration = durations.get(rel);
      if (!Number.isInteger(duration) || duration <= 0) throw new Error(`Thiếu duration_ms hợp lệ cho ${rel}`);
      sentenceRows.push(
        `    (${sqlString(l.topic)}, ${sqlInt(l.sortOrder)}, ${sqlInt(s.position)},\n` +
          `     ${sqlString(s.textEn)},\n` +
          `     ${sqlString(s.textVi)},\n` +
          `     ${sqlInt(duration)}, ${sqlString(audioUrl(l.slug, s.position))})`,
      );
    }
  }
  return [
    '-- Seed 9 bài Shadowing (PRD 4.8, kiến trúc 4.4, Q33, Q50).',
    '--',
    '-- FILE SINH TỰ ĐỘNG bởi frontend/scripts/generate-shadowing-audio.mjs từ',
    '-- database/content/shadowing-lessons.json. Không sửa tay: sửa JSON rồi chạy lại script.',
    '-- * duration_ms đo từ file mp3 ở tốc độ 1.0x; audio_url trỏ tới frontend/public/audio/shadowing/.',
    '-- * Câu tham chiếu bài bằng (topic, sort_order) nên không cần id viết sẵn.',
    '-- * on conflict do nothing: chạy lại (ví dụ chạy tay) không tạo bản sao và không lỗi.',
    '',
    'insert into shadowing_lesson (id, topic, title, accent, sort_order)',
    'values',
    `${lessonRows.join(',\n')}`,
    'on conflict (topic, sort_order) do nothing;',
    '',
    'insert into shadowing_sentence (id, lesson_id, position, text_en, text_vi, duration_ms, audio_url)',
    'select gen_random_uuid(), l.id, v.position, v.text_en, v.text_vi, v.duration_ms, v.audio_url',
    'from (values',
    `${sentenceRows.join(',\n')}`,
    ') as v (topic, sort_order, position, text_en, text_vi, duration_ms, audio_url)',
    'join shadowing_lesson l on l.topic = v.topic and l.sort_order = v.sort_order',
    'order by v.topic, v.sort_order, v.position',
    'on conflict (lesson_id, position) do nothing;',
    '',
  ].join('\n');
}

// ---------------------------------------------------------------------------
// Hàm thuần: đọc thời lượng MP3 (MPEG-1/2/2.5 Layer III)
// ---------------------------------------------------------------------------

const BITRATES_KBPS = {
  mpeg1: [0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320],
  mpeg2: [0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160],
};
const SAMPLE_RATES = {
  3: [44100, 48000, 32000], // MPEG-1
  2: [22050, 24000, 16000], // MPEG-2
  0: [11025, 12000, 8000], // MPEG-2.5
};

/** Kích thước tag ID3v2 ở đầu buffer (0 nếu không có). */
export function id3v2Size(buf, offset = 0) {
  if (buf.length < offset + 10 || buf.toString('latin1', offset, offset + 3) !== 'ID3') return 0;
  const flags = buf[offset + 5];
  const size = ((buf[offset + 6] & 0x7f) << 21) | ((buf[offset + 7] & 0x7f) << 14) | ((buf[offset + 8] & 0x7f) << 7) | (buf[offset + 9] & 0x7f);
  return 10 + size + (flags & 0x10 ? 10 : 0);
}

/** Đọc header khung Layer III tại offset; null nếu không phải header hợp lệ. */
export function parseFrameHeader(buf, offset) {
  if (offset + 4 > buf.length) return null;
  const b1 = buf[offset + 1];
  const b2 = buf[offset + 2];
  const b3 = buf[offset + 3];
  if (buf[offset] !== 0xff || (b1 & 0xe0) !== 0xe0) return null;
  const versionBits = (b1 >> 3) & 0x03;
  const layerBits = (b1 >> 1) & 0x03;
  if (versionBits === 1 || layerBits !== 1) return null; // phiên bản dự trữ hoặc không phải Layer III
  const bitrateIndex = b2 >> 4;
  const sampleRateIndex = (b2 >> 2) & 0x03;
  if (bitrateIndex === 0 || bitrateIndex === 15 || sampleRateIndex === 3) return null; // free-format/không hợp lệ
  const isMpeg1 = versionBits === 3;
  const bitrate = (isMpeg1 ? BITRATES_KBPS.mpeg1 : BITRATES_KBPS.mpeg2)[bitrateIndex] * 1000;
  const sampleRate = SAMPLE_RATES[versionBits][sampleRateIndex];
  const padding = (b2 >> 1) & 0x01;
  const mono = b3 >> 6 === 3;
  const samplesPerFrame = isMpeg1 ? 1152 : 576;
  const frameLength = Math.floor(((isMpeg1 ? 144 : 72) * bitrate) / sampleRate) + padding;
  const sideInfoLength = isMpeg1 ? (mono ? 17 : 32) : mono ? 9 : 17;
  return { isMpeg1, bitrate, sampleRate, samplesPerFrame, frameLength, sideInfoLength };
}

/** Đọc header Xing/Info (và thẻ LAME nếu có) trong khung đầu tiên; null nếu không có. */
function parseXing(buf, offset, header) {
  let p = offset + 4 + header.sideInfoLength;
  if (p + 8 > buf.length) return null;
  const tag = buf.toString('latin1', p, p + 4);
  if (tag !== 'Xing' && tag !== 'Info') return null;
  const flags = buf.readUInt32BE(p + 4);
  p += 8;
  if (!(flags & 0x01)) return { frames: null };
  if (p + 4 > buf.length) return null;
  const frames = buf.readUInt32BE(p);
  p += 4;
  if (flags & 0x02) p += 4; // số byte
  if (flags & 0x04) p += 100; // TOC
  if (flags & 0x08) p += 4; // chất lượng
  // Thẻ LAME/Lavc (36 byte) ghi encoder delay và padding (12 bit mỗi giá trị) ở byte 21–23.
  let delay = 0;
  let paddingSamples = 0;
  if (p + 24 <= buf.length) {
    const encoder = buf.toString('latin1', p, p + 4);
    if (encoder === 'LAME' || encoder === 'Lavc' || encoder === 'Lavf' || encoder === 'L3.9') {
      const d = buf.readUIntBE(p + 21, 3);
      delay = d >> 12;
      paddingSamples = d & 0xfff;
    }
  }
  return { frames, delay, paddingSamples };
}

/**
 * Thời lượng (ms, làm tròn) của file MP3 Layer III.
 * Có Xing/Info với số khung ⇒ tính từ số khung (VBR và CBR do LAME/ffmpeg ghi), trừ delay/padding nếu có.
 * Không có ⇒ duyệt từng khung tới hết dữ liệu (CBR hoặc VBR không header).
 */
export function mp3DurationMs(buf) {
  if (!Buffer.isBuffer(buf)) throw new TypeError('Cần Buffer');
  let offset = id3v2Size(buf);
  // Tìm khung đầu tiên (có thể có vài byte rác sau ID3).
  let first = null;
  for (; offset + 4 <= buf.length; offset++) {
    const h = parseFrameHeader(buf, offset);
    if (h && (offset + h.frameLength === buf.length || parseFrameHeader(buf, offset + h.frameLength))) {
      first = h;
      break;
    }
  }
  if (!first) throw new Error('Không tìm thấy khung MP3 Layer III hợp lệ');

  const xing = parseXing(buf, offset, first);
  if (xing && xing.frames) {
    const samples = xing.frames * first.samplesPerFrame - xing.delay - xing.paddingSamples;
    return Math.round((Math.max(samples, 0) * 1000) / first.sampleRate);
  }

  let samples = 0;
  let frames = 0;
  let pos = offset;
  if (xing) pos += first.frameLength; // khung Info không có số khung: bỏ qua, nó không chứa âm thanh
  while (pos + 4 <= buf.length) {
    const h = parseFrameHeader(buf, pos);
    if (!h || h.sampleRate !== first.sampleRate) break; // hết khung (ID3v1 "TAG", APE, rác)
    if (pos + h.frameLength > buf.length) break; // khung cuối bị cắt
    samples += h.samplesPerFrame;
    frames++;
    pos += h.frameLength;
  }
  if (frames === 0) throw new Error('File MP3 không có khung âm thanh');
  return Math.round((samples * 1000) / first.sampleRate);
}

// ---------------------------------------------------------------------------
// Phần có tác dụng phụ: đọc/ghi file, gọi mạng
// ---------------------------------------------------------------------------

export function parseArgs(argv) {
  const opts = { dryRun: false, migrationFile: DEFAULT_MIGRATION_FILE };
  for (const arg of argv) {
    if (arg === '--dry-run') opts.dryRun = true;
    else if (arg.startsWith('--migration=')) opts.migrationFile = arg.slice('--migration='.length);
    else if (arg === '--help' || arg === '-h') opts.help = true;
    else throw new Error(`Tham số không hợp lệ: ${arg}`);
  }
  if (!/^V\d+__[a-z0-9_]+\.sql$/.test(opts.migrationFile)) {
    throw new Error(`Tên migration không hợp lệ: ${opts.migrationFile} (dạng V6__seed_shadowing.sql)`);
  }
  return opts;
}

async function readJson(file, fallback) {
  if (!existsSync(file)) return fallback;
  return JSON.parse(await readFile(file, 'utf8'));
}

async function writeFileAtomic(file, data) {
  await mkdir(path.dirname(file), { recursive: true });
  const tmp = `${file}.tmp`;
  await writeFile(tmp, data);
  await rename(tmp, file);
}

const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

async function synthesize(apiKey, text, voiceId) {
  for (let attempt = 1; ; attempt++) {
    const res = await fetch(UNREAL_SPEECH_ENDPOINT, {
      method: 'POST',
      headers: { Authorization: `Bearer ${apiKey}`, 'Content-Type': 'application/json' },
      body: JSON.stringify({ Text: text, VoiceId: voiceId, Bitrate: BITRATE, Speed: SPEED, Pitch: PITCH, Codec: CODEC }),
      signal: AbortSignal.timeout(60_000),
    });
    if (res.ok) {
      const buf = Buffer.from(await res.arrayBuffer());
      mp3DurationMs(buf); // ném lỗi nếu không phải mp3 (ví dụ API trả JSON lỗi với mã 200)
      return buf;
    }
    const retryable = res.status === 429 || res.status >= 500;
    const detail = (await res.text()).slice(0, 300);
    if (!retryable || attempt >= MAX_ATTEMPTS) {
      throw new Error(`Unreal Speech trả ${res.status}: ${detail}`);
    }
    const wait = 2000 * 2 ** (attempt - 1);
    console.warn(`  Unreal Speech trả ${res.status}, thử lại sau ${wait / 1000}s...`);
    await sleep(wait);
  }
}

async function main() {
  const opts = parseArgs(process.argv.slice(2));
  if (opts.help) {
    console.log('Cách dùng: node [--env-file=../.env] scripts/generate-shadowing-audio.mjs [--dry-run] [--migration=V6__seed_shadowing.sql]');
    return;
  }

  const content = JSON.parse(await readFile(CONTENT_FILE, 'utf8'));
  const { errors, warnings } = validateContent(content);
  for (const w of warnings) console.warn(`Lưu ý: ${w}`);
  if (errors.length > 0) {
    for (const e of errors) console.error(`Lỗi: ${e}`);
    throw new Error(`Nội dung không hợp lệ (${errors.length} lỗi).`);
  }

  const manifest = await readJson(MANIFEST_FILE, {});
  const jobs = content.lessons.flatMap((l) =>
    l.sentences.map((s) => {
      const rel = audioRelativePath(l.slug, s.position);
      const voiceId = VOICES[l.voice];
      const hash = contentHash(s.textEn, voiceId);
      const upToDate = manifest[rel]?.hash === hash && existsSync(path.join(AUDIO_DIR, rel));
      return { rel, text: s.textEn, voiceId, hash, upToDate };
    }),
  );
  const pending = jobs.filter((j) => !j.upToDate);
  const totalChars = countCharacters(content);
  const pendingChars = pending.reduce((sum, j) => sum + j.text.length, 0);
  const sentenceCount = jobs.length;

  console.log(`Nội dung hợp lệ: ${content.lessons.length} bài, ${sentenceCount} câu, ${totalChars} ký tự tiếng Anh.`);
  console.log(`Cần tạo: ${pending.length} câu, ${pendingChars} ký tự sẽ gửi Unreal Speech; đã có sẵn: ${sentenceCount - pending.length} câu.`);

  if (opts.dryRun) {
    console.log('--dry-run: không gọi mạng, không ghi file.');
    return;
  }

  if (pending.length > 0) {
    const apiKey = process.env.UNREAL_SPEECH_API_KEY;
    if (!apiKey) {
      throw new Error('Thiếu UNREAL_SPEECH_API_KEY. Đặt trong .env ở gốc repo rồi chạy: node --env-file=../.env scripts/generate-shadowing-audio.mjs');
    }
    for (const [i, job] of pending.entries()) {
      if (i > 0) await sleep(REQUEST_GAP_MS);
      console.log(`[${i + 1}/${pending.length}] ${job.rel} (${job.voiceId}, ${job.text.length} ký tự)`);
      const audio = await synthesize(apiKey, job.text, job.voiceId);
      await writeFileAtomic(path.join(AUDIO_DIR, job.rel), audio);
      manifest[job.rel] = { hash: job.hash, bytes: audio.length };
      // Ghi manifest sau mỗi câu để lần chạy sau tiếp tục được nếu bị ngắt giữa chừng.
      await writeFileAtomic(MANIFEST_FILE, `${JSON.stringify(sortKeys(manifest), null, 2)}\n`);
    }
  }

  // Chỉ sinh seed khi đủ file cho mọi câu.
  const durations = new Map();
  let totalBytes = 0;
  for (const job of jobs) {
    const file = path.join(AUDIO_DIR, job.rel);
    if (!existsSync(file)) throw new Error(`Thiếu ${job.rel}; không sinh migration seed.`);
    const buf = await readFile(file);
    totalBytes += buf.length;
    durations.set(job.rel, mp3DurationMs(buf));
  }
  const expected = new Set(jobs.map((j) => j.rel));
  const stale = Object.keys(manifest).filter((k) => !expected.has(k));
  if (stale.length > 0) console.warn(`Lưu ý: manifest có file không còn dùng (xóa tay nếu không cần): ${stale.join(', ')}`);

  const migrationPath = path.join(MIGRATIONS_DIR, opts.migrationFile);
  await writeFileAtomic(migrationPath, buildSeedSql(content, durations));
  const totalMs = [...durations.values()].reduce((a, b) => a + b, 0);
  console.log(`Đã ghi ${path.relative(REPO_DIR, migrationPath)}: ${sentenceCount} câu, tổng ${(totalMs / 1000).toFixed(1)} s âm thanh, ${(totalBytes / 1024 / 1024).toFixed(2)} MB.`);
}

function sortKeys(obj) {
  return Object.fromEntries(Object.entries(obj).sort(([a], [b]) => a.localeCompare(b)));
}

if (process.argv[1] && import.meta.url === pathToFileURL(path.resolve(process.argv[1])).href) {
  main().catch((err) => {
    console.error(err.message);
    process.exitCode = 1;
  });
}
