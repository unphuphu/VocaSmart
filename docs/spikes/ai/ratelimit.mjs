// Mục 2: cố ý gây 429 trên Groq (model nhỏ nhất) và ghi header/thân lỗi.
//   node ratelimit.mjs rpm   -> bắn loạt request nhỏ song song để thử hạn mức phút (RPM)
//   node ratelimit.mjs tpm   -> hai request prompt lớn liên tiếp để thử token/phút (TPM)
//   node ratelimit.mjs stream-> 429 khi gọi stream
import { GROQ, post, stream, rateHeaders, short } from './lib.mjs';

const mode = process.argv[2] ?? 'rpm';
const model = 'openai/gpt-oss-20b';
const small = { model, max_tokens: 1, reasoning_effort: 'low', messages: [{ role: 'user', content: 'hi' }] };

if (mode === 'rpm') {
  const n = Number(process.argv[3] ?? 40);
  const rs = await Promise.all(Array.from({ length: n }, () => post(`${GROQ}/chat/completions`, small)));
  const by = {}; rs.forEach((r) => (by[r.status] = (by[r.status] ?? 0) + 1));
  console.log('phân bố mã:', JSON.stringify(by));
  const bad = rs.find((r) => r.status === 429);
  if (bad) { console.log('429 headers:', JSON.stringify(bad.headers, null, 1)); console.log('429 body:', short(bad.body, 600)); }
} else if (mode === 'tpm') {
  const big = { ...small, messages: [{ role: 'user', content: 'hello '.repeat(5200) + '\nReply ok.' }] };
  for (let i = 0; i < 3; i++) {
    const r = await post(`${GROQ}/chat/completions`, big);
    console.log(`lần ${i + 1}: ${r.status} ${r.ms}ms`, JSON.stringify(rateHeaders(r.headers)));
    if (r.status !== 200) { console.log('headers đầy đủ:', JSON.stringify(r.headers)); console.log('body:', short(r.body, 700)); }
  }
} else if (mode === 'otpm') {
  // Qwen 3.8 trên Groq có thêm hạn mức token ĐẦU RA mỗi phút (OTPM)
  for (let i = 0; i < 9; i++) {
    const r = await post(`${GROQ}/chat/completions`, { model: 'qwen/qwen3.8-27b', max_tokens: 600, messages: [{ role: 'user', content: 'Write a 120-word story about a cat.' }] });
    console.log(i, r.status, JSON.stringify(rateHeaders(r.headers)), r.status === 200 ? 'completion_tokens=' + r.body.usage.completion_tokens : '');
    if (r.status !== 200) { console.log(short(r.body, 600).replace(/org_[a-z0-9]+/g, 'org_X')); break; }
  }
} else if (mode === 'stream') {
  const big = { ...small, stream: true, messages: [{ role: 'user', content: 'hello '.repeat(5200) + '\nReply ok.' }] };
  for (let i = 0; i < 3; i++) {
    const r = await stream(`${GROQ}/chat/completions`, big);
    console.log(`stream lần ${i + 1}: ${r.status}`, JSON.stringify(rateHeaders(r.headers)), r.errorBody ? short(r.errorBody, 500) : '');
  }
}
