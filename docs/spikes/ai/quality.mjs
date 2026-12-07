// Mục 5: structured output (prompt-only như BeanOutputConverter của Spring AI) + chất lượng dịch Anh-Việt/Việt-Anh + mở đầu hội thoại.
// Cách chạy: AI_CLOUDFLARE_ACCOUNT_ID=... NODE_USE_ENV_PROXY=1 node quality.mjs [lọc-tên-model] > ket-qua.txt
import { GROQ, cfBase, post, short } from './lib.mjs';
import { GEMINI } from './gemini.mjs';

const filter = process.argv[2];
const models = [
  { id: 'groq/gpt-oss-120b', url: `${GROQ}/chat/completions`, extra: { model: 'openai/gpt-oss-120b', reasoning_effort: 'low' } },
  { id: 'groq/qwen3.8-27b', url: `${GROQ}/chat/completions`, extra: { model: 'qwen/qwen3.8-27b' } },
  { id: 'groq/gpt-oss-20b', url: `${GROQ}/chat/completions`, extra: { model: 'openai/gpt-oss-20b', reasoning_effort: 'low' } },
  { id: 'gemini/3.5-flash-lite', url: `${GEMINI}/chat/completions`, extra: { model: 'gemini-3.5-flash-lite', reasoning_effort: 'minimal' } },
  { id: 'gemini/3.5-flash', url: `${GEMINI}/chat/completions`, extra: { model: 'gemini-3.5-flash', reasoning_effort: 'none' } },
  { id: 'cf/llama-3.3-70b', cf: true, extra: { model: '@cf/meta/llama-3.3-70b-instruct-fp8-fast' } },
  { id: 'cf/gpt-oss-120b', cf: true, extra: { model: '@cf/openai/gpt-oss-120b', reasoning_effort: 'low' } },
  { id: 'cf/qwen3.8-27b', cf: true, extra: { model: '@cf/qwen/qwen3.8-27b' } },
  { id: 'cf/gemma-4-26b', cf: true, extra: { model: '@cf/google/gemma-4-26b-a4b-it' } },
].filter((m) => !filter || m.id.includes(filter));

const EN = [
  'I have been learning English for three years, but I still find phrasal verbs confusing.',
  'Could you please send me the report before the meeting tomorrow morning?',
  'She gave up smoking because her doctor warned her about the risks.',
  'The weather is unpredictable, so we should bring an umbrella just in case.',
  "He's really looking forward to visiting his grandparents in the countryside.",
];
const VI = [
  'Tôi đang chuẩn bị cho kỳ thi IELTS vào tháng sau nên mỗi ngày đều luyện nghe.',
  'Làm ơn cho tôi biết nhà vệ sinh ở đâu, tôi đang hơi vội.',
  'Dù trời mưa to, chúng tôi vẫn quyết định đi dạo quanh hồ.',
  'Anh ấy vừa mới chuyển đến thành phố này nên chưa quen đường.',
  'Cuối tuần này bạn có rảnh không? Mình muốn rủ bạn đi xem phim.',
];
const TOPICS = ['đi du lịch Nhật Bản', 'phỏng vấn xin việc ở công ty công nghệ'];
const POS = ['noun', 'verb', 'adjective', 'adverb', 'preposition', 'other'];

const trSys = (src, tgt) => `You are a professional translator. Translate the user's text from ${src} to ${tgt}. Respond with ONLY a JSON object, no markdown, in this exact shape: {"translation": string, "highlights": [{"term": string, "meaning": string, "partOfSpeech": one of ${POS.join('|')}}]}. "highlights" has 1 to 3 useful English words or phrases from the text (the English side), "meaning" is their Vietnamese meaning.`;
const opSys = 'You design English-practice roleplay conversations for Vietnamese learners. Given a topic written in Vietnamese, respond with ONLY a JSON object, no markdown: {"characterName": string, "topicEn": string (topic in English), "topicVi": string (topic in Vietnamese), "greeting": string (1-2 English sentences, in character), "suggestions": [{"en": string, "vi": string}, exactly 3 items]}.';

function parseJson(txt) {
  if (typeof txt !== 'string') return { ok: false, why: 'không có nội dung' };
  let t = txt.trim();
  const fenced = /^```(?:json)?\s*([\s\S]*?)```$/.exec(t);
  const wasFenced = !!fenced; if (fenced) t = fenced[1].trim();
  try { return { ok: true, v: JSON.parse(t), fenced: wasFenced }; } catch (e) { return { ok: false, why: 'JSON hỏng: ' + short(txt, 120) }; }
}
function checkTr(v) {
  if (typeof v.translation !== 'string' || !v.translation) return 'thiếu translation';
  if (!Array.isArray(v.highlights) || !v.highlights.length) return 'thiếu highlights';
  for (const h of v.highlights) if (typeof h.term !== 'string' || typeof h.meaning !== 'string') return 'highlight sai kiểu';
  const bad = v.highlights.filter((h) => h.partOfSpeech && !POS.includes(h.partOfSpeech));
  return bad.length ? 'partOfSpeech lạ: ' + bad.map((b) => b.partOfSpeech).join(',') : null;
}
function checkOp(v) {
  for (const k of ['characterName', 'topicEn', 'topicVi', 'greeting']) if (typeof v[k] !== 'string' || !v[k]) return 'thiếu ' + k;
  if (!Array.isArray(v.suggestions) || v.suggestions.length !== 3) return 'suggestions != 3';
  if (v.suggestions.some((s) => !s.en || !s.vi)) return 'suggestion thiếu en/vi';
  return null;
}

async function call(m, sys, user, max = 600) {
  const body = { ...m.extra, max_tokens: max, temperature: 0.3, messages: [{ role: 'system', content: sys }, { role: 'user', content: user }] };
  const url = m.cf ? `${cfBase()}/v1/chat/completions` : m.url;
  const r = await post(url, body);
  return { r, text: r.body?.choices?.[0]?.message?.content, finish: r.body?.choices?.[0]?.finish_reason, usage: r.body?.usage };
}

for (const m of models) {
  console.log(`\n==================== ${m.id}`);
  const stats = { n: 0, ok: 0, fenced: 0, lat: [], neurons: 0, errs: [] };
  const run = async (label, sys, user, checker) => {
    const { r, text, finish, usage } = await call(m, sys, user);
    stats.n++; stats.lat.push(r.ms); stats.neurons += usage?.neurons ?? 0;
    if (r.status !== 200) { stats.errs.push(`${label}: HTTP ${r.status} ${short(r.body, 150)}`); console.log(`[${label}] HTTP ${r.status}`, short(r.body, 200)); return; }
    const p = parseJson(text);
    if (!p.ok) { stats.errs.push(`${label}: ${p.why} (finish=${finish})`); console.log(`[${label}] ${p.why} finish=${finish}`); return; }
    if (p.fenced) stats.fenced++;
    const bad = checker(p.v);
    if (bad) { stats.errs.push(`${label}: ${bad}`); console.log(`[${label}] SAI SCHEMA: ${bad}`, short(p.v, 200)); return; }
    stats.ok++;
    console.log(`[${label}] ${r.ms}ms | ${short(user, 70)}\n    => ${p.v.translation ?? p.v.greeting}` + (p.v.highlights ? `\n    hl: ${p.v.highlights.map((h) => `${h.term}=${h.meaning}(${h.partOfSpeech ?? '-'})`).join('; ')}` : `\n    ${p.v.characterName} | ${p.v.topicEn} | ${p.v.topicVi}\n    sg: ${p.v.suggestions.map((s) => s.en + ' / ' + s.vi).join(' | ')}`));
  };
  for (const [i, s] of EN.entries()) await run(`EN→VI #${i + 1}`, trSys('English', 'Vietnamese'), s, checkTr);
  for (const [i, s] of VI.entries()) await run(`VI→EN #${i + 1}`, trSys('Vietnamese', 'English'), s, checkTr);
  for (const [i, s] of TOPICS.entries()) await run(`OPEN #${i + 1}`, opSys, s, checkOp);
  const lat = stats.lat.sort((a, b) => a - b);
  console.log(`TÓM TẮT ${m.id}: hợp lệ ${stats.ok}/${stats.n}, bọc \`\`\` ${stats.fenced}, độ trễ trung vị ${lat[Math.floor(lat.length / 2)]}ms, max ${lat[lat.length - 1]}ms, neurons ${stats.neurons.toFixed(1)}`);
  if (stats.errs.length) console.log('  lỗi:', stats.errs.join(' || '));
}
