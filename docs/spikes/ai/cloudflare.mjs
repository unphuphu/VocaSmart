// Cloudflare Workers AI: endpoint, header, usage/neurons, model khả dụng. Cần AI_CLOUDFLARE_ACCOUNT_ID.
import { cfBase, post, rateHeaders, short } from './lib.mjs';

const base = cfBase();
const LLAMA = '@cf/meta/llama-3.3-70b-instruct-fp8-fast';
const msgs = [{ role: 'user', content: 'Say hi in 3 words.' }];

// 1) Gọi gốc (ai/run)
let r = await post(`${base}/run/${LLAMA}`, { messages: msgs, max_tokens: 20 });
console.log('native run:', r.status, r.ms + 'ms', 'headers:', JSON.stringify(rateHeaders(r.headers)));
console.log(' body:', short(r.body, 400));

// 2) Endpoint tương thích OpenAI
r = await post(`${base}/v1/chat/completions`, { model: LLAMA, messages: msgs, max_tokens: 20 });
console.log('openai-compat:', r.status, r.ms + 'ms', 'headers:', JSON.stringify(rateHeaders(r.headers)));
console.log(' body:', short(r.body, 600));

// 3) Model có trong tài khoản (tìm text generation)
const res = await fetch(`${base}/models/search?task=Text%20Generation&per_page=100`);
const j = await res.json();
console.log('models/search:', res.status, 'số model:', j.result?.length);
for (const m of j.result ?? []) console.log(' -', m.name);

// 4) Neurons cho một request tối thiểu (1 token đầu ra)
r = await post(`${base}/v1/chat/completions`, { model: LLAMA, messages: [{ role: 'user', content: 'hi' }], max_tokens: 1 });
console.log('request tối thiểu usage:', JSON.stringify(r.body?.usage));
