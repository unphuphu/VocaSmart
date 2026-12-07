// Mục 4: hủy stream giữa chừng. Quan sát qua header x-ratelimit-remaining-tokens của Groq
// (đọc trước, sau khi hủy, và sau một request đầy đủ cùng kích thước để so sánh).
import { GROQ, cfBase, stream, post } from './lib.mjs';

const model = 'openai/gpt-oss-20b';
const ping = () => post(`${GROQ}/chat/completions`, { model, max_tokens: 1, reasoning_effort: 'low', messages: [{ role: 'user', content: 'hi' }] });
const long = { model, reasoning_effort: 'low', max_tokens: 1000, stream: true, stream_options: { include_usage: true },
  messages: [{ role: 'user', content: 'Write a long essay of about 600 words about the history of tea.' }] };

const hdr = (r) => `remainingTokens=${r.headers['x-ratelimit-remaining-tokens']} remainingReq=${r.headers['x-ratelimit-remaining-requests']} resetTok=${r.headers['x-ratelimit-reset-tokens']}`;
const a = await ping(); console.log('trước      ', hdr(a));
const t0 = Date.now();
const ab = await stream(`${GROQ}/chat/completions`, long, { abortAfterChars: 100 });
console.log('hủy sau', ab.text.length, 'ký tự; aborted=', ab.aborted, 'usage nhận được=', JSON.stringify(ab.usage));
const b = await ping(); console.log('sau khi hủy', hdr(b), `(+${Date.now() - t0}ms)`);
await new Promise((r) => setTimeout(r, 15000));
const c = await ping(); console.log('sau 15s    ', hdr(c));
const t1 = Date.now();
const full = await stream(`${GROQ}/chat/completions`, long);
console.log('đầy đủ: ký tự=', full.text.length, 'usage=', JSON.stringify(full.usage));
const d = await ping(); console.log('sau đầy đủ ', hdr(d), `(+${Date.now() - t1}ms)`);

if (process.env.AI_CLOUDFLARE_ACCOUNT_ID) {
  const cf = await stream(`${cfBase()}/v1/chat/completions`, { model: '@cf/meta/llama-3.3-70b-instruct-fp8-fast', stream: true, max_tokens: 1000, messages: long.messages }, { abortAfterChars: 100 });
  console.log('Cloudflare hủy: aborted=', cf.aborted, 'ký tự', cf.text.length, 'usage', JSON.stringify(cf.usage), '(không có số liệu phía server để so sánh)');
}
