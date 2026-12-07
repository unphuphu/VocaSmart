// Test cho generate-shadowing-audio.mjs. Chạy: node --test frontend/scripts/
// (Vitest chỉ quét src/, nên script dùng node:test.)
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import path from 'node:path';
import { describe, it } from 'node:test';

import {
  audioUrl,
  buildSeedSql,
  countCharacters,
  id3v2Size,
  mp3DurationMs,
  parseArgs,
  parseFrameHeader,
  sqlString,
  validateContent,
} from './generate-shadowing-audio.mjs';

const CONTENT_FILE = path.resolve(import.meta.dirname, '../../database/content/shadowing-lessons.json');

function sentence(position, textEn = 'This is a sentence that is long enough to repeat.') {
  return { position, textEn, textVi: 'Đây là một câu đủ dài để nhại lại.' };
}

function sampleContent() {
  const lessons = [];
  for (const [t, topic] of ['OFFICE', 'IELTS', 'DAILY'].entries()) {
    for (let order = 1; order <= 3; order++) {
      lessons.push({
        slug: `${topic.toLowerCase()}-${order}`,
        topic,
        title: `Lesson ${t}-${order}`,
        sortOrder: order,
        voice: order % 2 ? 'female' : 'male',
        sentences: [1, 2, 3, 4].map((p) => sentence(p)),
      });
    }
  }
  return { lessons };
}

// --- Dựng buffer MP3 ---------------------------------------------------------

/** Header khung MPEG-1 Layer III, không CRC. bitrateIndex 9 = 128 kbps; srIndex 0 = 44100 Hz. */
function mpeg1Header({ bitrateIndex = 9, srIndex = 0, padding = 0, mono = false } = {}) {
  return Buffer.from([0xff, 0xfb, (bitrateIndex << 4) | (srIndex << 2) | (padding << 1), mono ? 0xc0 : 0x00]);
}

/** Header khung MPEG-2 Layer III: bitrateIndex 8 = 64 kbps; srIndex 0 = 22050 Hz. */
function mpeg2Header({ bitrateIndex = 8, srIndex = 0, mono = true } = {}) {
  return Buffer.from([0xff, 0xf3, (bitrateIndex << 4) | (srIndex << 2), mono ? 0xc0 : 0x00]);
}

function frame(header, length) {
  const buf = Buffer.alloc(length);
  header.copy(buf, 0);
  return buf;
}

function id3Tag(payloadSize) {
  const buf = Buffer.alloc(10 + payloadSize);
  buf.write('ID3', 0, 'latin1');
  buf[3] = 4; // ID3v2.4
  buf[6] = (payloadSize >> 21) & 0x7f;
  buf[7] = (payloadSize >> 14) & 0x7f;
  buf[8] = (payloadSize >> 7) & 0x7f;
  buf[9] = payloadSize & 0x7f;
  return buf;
}

/** Khung đầu có header Xing/Info (stereo MPEG-1: side info 32 byte) kèm thẻ LAME tùy chọn. */
function xingFrame({ tag = 'Xing', frames, delay, paddingSamples }) {
  const buf = frame(mpeg1Header(), 417);
  let p = 4 + 32;
  buf.write(tag, p, 'latin1');
  buf.writeUInt32BE(frames === undefined ? 0 : 0x01, p + 4);
  p += 8;
  if (frames !== undefined) {
    buf.writeUInt32BE(frames, p);
    p += 4;
  }
  if (delay !== undefined) {
    buf.write('LAME3.100', p, 'latin1');
    buf.writeUIntBE((delay << 12) | paddingSamples, p + 21, 3);
  }
  return buf;
}

// --- Test ---------------------------------------------------------------------

describe('validateContent', () => {
  it('chấp nhận nội dung hợp lệ', () => {
    assert.deepEqual(validateContent(sampleContent()).errors, []);
  });

  it('nội dung thật trong database/content hợp lệ', () => {
    const content = JSON.parse(readFileSync(CONTENT_FILE, 'utf8'));
    const { errors, warnings } = validateContent(content);
    assert.deepEqual(errors, []);
    assert.deepEqual(warnings, []);
  });

  it('báo lỗi khi không đủ 9 bài hoặc chủ đề thiếu bài', () => {
    const c = sampleContent();
    c.lessons.pop();
    const { errors } = validateContent(c);
    assert.ok(errors.some((e) => e.includes('đúng 9 bài')));
    assert.ok(errors.some((e) => e.includes('Chủ đề DAILY')));
  });

  it('báo lỗi khi số câu ngoài 4–8', () => {
    const c = sampleContent();
    c.lessons[0].sentences = c.lessons[0].sentences.slice(0, 3);
    c.lessons[1].sentences = [1, 2, 3, 4, 5, 6, 7, 8, 9].map((p) => sentence(p));
    const { errors } = validateContent(c);
    assert.equal(errors.filter((e) => e.includes('cần 4–8 câu')).length, 2);
  });

  it('báo lỗi câu rỗng, quá 300 ký tự và position không liên tục', () => {
    const c = sampleContent();
    c.lessons[0].sentences[0].textEn = '   ';
    c.lessons[0].sentences[1].textVi = 'a'.repeat(301);
    c.lessons[0].sentences[2].position = 7;
    c.lessons[0].sentences[3].textEn = 'Tab\tinside a sentence that is long enough.';
    const { errors } = validateContent(c);
    assert.ok(errors.some((e) => e.includes('textEn không được rỗng')));
    assert.ok(errors.some((e) => e.includes('dài 301 ký tự')));
    assert.ok(errors.some((e) => e.includes('position phải là 3')));
    assert.ok(errors.some((e) => e.includes('chứa ký tự điều khiển')));
  });

  it('báo lỗi slug trùng và sortOrder trùng trong cùng chủ đề', () => {
    const c = sampleContent();
    c.lessons[1].slug = c.lessons[0].slug;
    c.lessons[2].sortOrder = 1;
    const { errors } = validateContent(c);
    assert.ok(errors.some((e) => e.includes('slug bị trùng')));
    assert.ok(errors.some((e) => e.includes('sortOrder 1 bị trùng')));
  });

  it('báo lỗi topic, voice và slug sai định dạng', () => {
    const c = sampleContent();
    c.lessons[0].topic = 'WORK';
    c.lessons[1].voice = 'robot';
    c.lessons[2].slug = 'Office 3';
    const { errors } = validateContent(c);
    assert.ok(errors.some((e) => e.includes('topic phải là')));
    assert.ok(errors.some((e) => e.includes('voice phải là')));
    assert.ok(errors.some((e) => e.includes('slug phải gồm')));
  });

  it('cảnh báo (không chặn) câu quá ngắn để nhại lại', () => {
    const c = sampleContent();
    c.lessons[0].sentences[0].textEn = 'Hi there.';
    const { errors, warnings } = validateContent(c);
    assert.deepEqual(errors, []);
    assert.equal(warnings.length, 1);
  });

  it('báo lỗi khi thiếu mảng lessons', () => {
    assert.deepEqual(validateContent({}).errors, ['Thiếu mảng "lessons".']);
  });
});

describe('countCharacters', () => {
  it('cộng độ dài textEn của mọi câu', () => {
    const c = sampleContent();
    assert.equal(countCharacters(c), 9 * 4 * c.lessons[0].sentences[0].textEn.length);
  });
});

describe('sqlString', () => {
  it('nhân đôi dấu nháy đơn', () => {
    assert.equal(sqlString("Let's go"), "'Let''s go'");
    assert.equal(sqlString("''"), "''''''");
  });

  it('giữ nguyên dấu tiếng Việt và dấu gạch chéo ngược', () => {
    assert.equal(sqlString('Chào buổi sáng \\n'), "'Chào buổi sáng \\n'");
  });

  it('từ chối ký tự NUL và giá trị không phải chuỗi', () => {
    assert.throws(() => sqlString('a\u0000b'));
    assert.throws(() => sqlString(1));
  });
});

describe('buildSeedSql', () => {
  const c = sampleContent();
  c.lessons[0].title = "Manager's Meeting";
  c.lessons[0].sentences[0].textEn = "Let's keep today's stand-up short.";
  const durations = new Map();
  for (const l of c.lessons) for (const s of l.sentences) durations.set(`${l.slug}/0${s.position}.mp3`, 1000 + s.position);

  it('sinh insert bài và câu với chuỗi đã escape và audio_url đúng', () => {
    const sql = buildSeedSql(c, durations);
    assert.match(sql, /insert into shadowing_lesson \(id, topic, title, accent, sort_order\)/);
    assert.ok(sql.includes("(gen_random_uuid(), 'OFFICE', 'Manager''s Meeting', 'en-US', 1)"));
    assert.ok(sql.includes("'Let''s keep today''s stand-up short.'"));
    assert.ok(sql.includes("1001, '/audio/shadowing/office-1/01.mp3')"));
    assert.ok(sql.includes('on conflict (topic, sort_order) do nothing;'));
    assert.ok(sql.includes('on conflict (lesson_id, position) do nothing;'));
    assert.equal(sql.match(/gen_random_uuid\(\), '(OFFICE|IELTS|DAILY)'/g).length, 9);
    assert.equal(sql.match(/'\/audio\/shadowing\//g).length, 36);
  });

  it('cùng đầu vào cho cùng kết quả, không phụ thuộc thứ tự bài trong JSON', () => {
    const reversed = { lessons: [...c.lessons].reverse() };
    assert.equal(buildSeedSql(reversed, durations), buildSeedSql(c, durations));
  });

  it('ném lỗi khi thiếu duration của một câu', () => {
    const partial = new Map(durations);
    partial.delete('daily-3/04.mp3');
    assert.throws(() => buildSeedSql(c, partial), /daily-3\/04\.mp3/);
  });

  it('audioUrl đệm position thành 2 chữ số', () => {
    assert.equal(audioUrl('ielts-2', 7), '/audio/shadowing/ielts-2/07.mp3');
    assert.equal(audioUrl('ielts-2', 12), '/audio/shadowing/ielts-2/12.mp3');
  });
});

describe('MP3', () => {
  it('đọc header MPEG-1 Layer III 128 kbps 44,1 kHz', () => {
    const h = parseFrameHeader(mpeg1Header(), 0);
    assert.equal(h.bitrate, 128000);
    assert.equal(h.sampleRate, 44100);
    assert.equal(h.samplesPerFrame, 1152);
    assert.equal(h.frameLength, 417);
    assert.equal(parseFrameHeader(mpeg1Header({ padding: 1 }), 0).frameLength, 418);
  });

  it('từ chối header không hợp lệ', () => {
    assert.equal(parseFrameHeader(Buffer.from([0xff, 0xfd, 0x90, 0x00]), 0), null); // Layer II
    assert.equal(parseFrameHeader(Buffer.from([0xff, 0xfb, 0xf0, 0x00]), 0), null); // bitrate 15
    assert.equal(parseFrameHeader(Buffer.from([0xff, 0xfb, 0x0c, 0x00]), 0), null); // free-format, sample rate 3
  });

  it('tính thời lượng CBR bằng cách duyệt khung', () => {
    const frames = Array.from({ length: 100 }, () => frame(mpeg1Header(), 417));
    assert.equal(mp3DurationMs(Buffer.concat(frames)), Math.round((100 * 1152 * 1000) / 44100)); // 2612
  });

  it('xử lý khung có padding, ID3v2 ở đầu và ID3v1 ở cuối', () => {
    const frames = [];
    for (let i = 0; i < 50; i++) {
      const padding = i % 3 === 0 ? 1 : 0;
      frames.push(frame(mpeg1Header({ padding }), 417 + padding));
    }
    const id3v1 = Buffer.alloc(128);
    id3v1.write('TAG', 0, 'latin1');
    const buf = Buffer.concat([id3Tag(300), ...frames, id3v1]);
    assert.equal(id3v2Size(buf), 310);
    assert.equal(mp3DurationMs(buf), Math.round((50 * 1152 * 1000) / 44100)); // 1306
  });

  it('tính thời lượng MPEG-2 (22,05 kHz, 576 mẫu/khung)', () => {
    const h = parseFrameHeader(mpeg2Header(), 0);
    assert.equal(h.frameLength, 208); // 72 * 64000 / 22050
    const frames = Array.from({ length: 40 }, () => frame(mpeg2Header(), 208));
    assert.equal(mp3DurationMs(Buffer.concat(frames)), Math.round((40 * 576 * 1000) / 22050)); // 1045
  });

  it('VBR có header Xing: lấy số khung từ header, không duyệt', () => {
    const buf = Buffer.concat([xingFrame({ frames: 1000 }), frame(mpeg1Header({ bitrateIndex: 5 }), 208), frame(mpeg1Header(), 417)]);
    assert.equal(mp3DurationMs(buf), Math.round((1000 * 1152 * 1000) / 44100)); // 26122
  });

  it('Xing có thẻ LAME: trừ encoder delay và padding', () => {
    const buf = Buffer.concat([xingFrame({ frames: 100, delay: 576, paddingSamples: 1000 }), frame(mpeg1Header(), 417)]);
    assert.equal(mp3DurationMs(buf), Math.round(((100 * 1152 - 576 - 1000) * 1000) / 44100)); // 2576
  });

  it('khung Info không có số khung: bỏ qua khung Info rồi duyệt phần còn lại', () => {
    const frames = Array.from({ length: 20 }, () => frame(mpeg1Header(), 417));
    const buf = Buffer.concat([xingFrame({ tag: 'Info' }), ...frames]);
    assert.equal(mp3DurationMs(buf), Math.round((20 * 1152 * 1000) / 44100));
  });

  it('ném lỗi với dữ liệu không phải MP3 (ví dụ JSON lỗi)', () => {
    assert.throws(() => mp3DurationMs(Buffer.from('{"error":"Unauthorized"}')), /Không tìm thấy khung/);
    assert.throws(() => mp3DurationMs('abc'), TypeError);
  });
});

describe('parseArgs', () => {
  it('đọc --dry-run và --migration', () => {
    assert.deepEqual(parseArgs([]), { dryRun: false, migrationFile: 'V6__seed_shadowing.sql' });
    assert.equal(parseArgs(['--dry-run']).dryRun, true);
    assert.equal(parseArgs(['--migration=V7__seed_shadowing.sql']).migrationFile, 'V7__seed_shadowing.sql');
  });

  it('từ chối tham số lạ và tên migration sai', () => {
    assert.throws(() => parseArgs(['--force']));
    assert.throws(() => parseArgs(['--migration=../evil.sql']));
  });
});
