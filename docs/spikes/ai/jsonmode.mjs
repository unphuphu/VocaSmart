// Mục 5: response_format (json_object / json_schema) có được chấp nhận không, mỗi model một request nhỏ.
import { GROQ, cfBase, post, short } from './lib.mjs';
import { GEMINI } from './gemini.mjs';

const targets = [
  ['groq/gpt-oss-120b', `${GROQ}/chat/completions`, { model: 'openai/gpt-oss-120b', reasoning_effort: 'low' }],
  ['groq/qwen3.8-27b', `${GROQ}/chat/completions`, { model: 'qwen/qwen3.8-27b' }],
  ['groq/gpt-oss-20b', `${GROQ}/chat/completions`, { model: 'openai/gpt-oss-20b', reasoning_effort: 'low' }],
  ['gemini/3.5-flash-lite', `${GEMINI}/chat/completions`, { model: 'gemini-3.5-flash-lite', reasoning_effort: 'minimal' }],
  ['cf/llama-3.3-70b', `${cfBase()}/v1/chat/completions`, { model: '@cf/meta/llama-3.3-70b-instruct-fp8-fast' }],
  ['cf/gpt-oss-120b', `${cfBase()}/v1/chat/completions`, { model: '@cf/openai/gpt-oss-120b', reasoning_effort: 'low' }],
];
const schema = { type: 'object', properties: { translation: { type: 'string' }, partOfSpeech: { type: 'string', enum: ['noun', 'verb', 'adjective', 'adverb', 'preposition', 'other'] } }, required: ['translation', 'partOfSpeech'], additionalProperties: false };
const msgs = [{ role: 'user', content: 'Translate "to give up" into Vietnamese and give its part of speech. Return JSON with keys translation, partOfSpeech.' }];
for (const [name, url, extra] of targets) {
  for (const [label, rf] of [['json_object', { type: 'json_object' }], ['json_schema', { type: 'json_schema', json_schema: { name: 'r', strict: true, schema } }]]) {
    const r = await post(url, { ...extra, max_tokens: 300, messages: msgs, response_format: rf });
    const c = r.body?.choices ?? r.body?.[0]?.choices;
    console.log(name.padEnd(22), label.padEnd(12), r.status, r.ms + 'ms', r.status === 200 ? short(c?.[0]?.message?.content, 120).replace(/\n/g, ' ') : short(r.body, 220));
  }
}
