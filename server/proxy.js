const http = require('http');
const fs = require('fs');

const PORT = Number(process.env.PORT || 8080);
const PROVIDER = (process.env.AI_PROVIDER || 'gemini').toLowerCase();
const API_KEY = process.env.AI_API_KEY || '';
const MODEL = process.env.AI_MODEL || (PROVIDER === 'openai' ? 'gpt-4o-mini' : 'gemini-2.5-flash');
const LIMITS = { free: 5, study: 100, deep: 500 };
const MAX_MESSAGE_CHARS = Number(process.env.MAX_MESSAGE_CHARS || 4000);
const DAILY_ANSWER_CAP = Number(process.env.DAILY_ANSWER_CAP || 1000);
const USAGE_FILE = process.env.USAGE_FILE || './usage.json';
const ALLOWED_ORIGIN = process.env.ALLOWED_ORIGIN || '*';

function parseAccountPlans() {
  try {
    const parsed = JSON.parse(process.env.ACCOUNT_PLANS_JSON || '{}');
    return parsed && typeof parsed === 'object' ? parsed : {};
  } catch (_) {
    return {};
  }
}
const ACCOUNT_PLANS = parseAccountPlans();

function loadUsage() {
  try {
    const parsed = JSON.parse(fs.readFileSync(USAGE_FILE, 'utf8'));
    return parsed && typeof parsed === 'object' ? parsed : {};
  } catch (_) {
    return {};
  }
}
let usage = loadUsage();

function saveUsage() {
  try {
    fs.writeFileSync(USAGE_FILE, JSON.stringify(usage, null, 2));
  } catch (_) {
    // Usage saving must never crash the answer path.
  }
}

function send(res, status, body) {
  const text = JSON.stringify(body);
  res.writeHead(status, {
    'Content-Type': 'application/json',
    'Access-Control-Allow-Origin': ALLOWED_ORIGIN,
    'Access-Control-Allow-Headers': 'Content-Type, Authorization',
    'Access-Control-Allow-Methods': 'GET,POST,OPTIONS'
  });
  res.end(text);
}

function today() {
  return new Date().toISOString().slice(0, 10);
}

function serverPlanFor(deviceId) {
  const plan = String(ACCOUNT_PLANS[deviceId] || 'free').toLowerCase();
  return LIMITS[plan] ? plan : 'free';
}

function checkLimit(deviceId) {
  const day = today();
  if (!usage[day]) usage[day] = { total: 0, devices: {} };
  if (usage[day].total >= DAILY_ANSWER_CAP) return { ok: false, error: 'Daily server cap reached' };

  const plan = serverPlanFor(deviceId);
  const limit = LIMITS[plan];
  const count = usage[day].devices[deviceId] || 0;
  if (count >= limit) return { ok: false, error: 'Daily answer limit reached' };

  usage[day].devices[deviceId] = count + 1;
  usage[day].total += 1;
  saveUsage();
  return { ok: true, plan };
}

async function fetchJson(url, options) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 30000);
  try {
    const res = await fetch(url, { ...options, signal: controller.signal });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) throw new Error('AI provider request failed');
    return data;
  } finally {
    clearTimeout(timer);
  }
}

async function askGemini(message) {
  const url = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(MODEL)}:generateContent`;
  const data = await fetchJson(url, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'x-goog-api-key': API_KEY
    },
    body: JSON.stringify({
      contents: [{ role: 'user', parts: [{ text: message }] }]
    })
  });
  return data.candidates?.[0]?.content?.parts?.map(p => p.text || '').join('') || '';
}

async function askOpenAI(message) {
  const data = await fetchJson('https://api.openai.com/v1/chat/completions', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${API_KEY}`
    },
    body: JSON.stringify({
      model: MODEL,
      messages: [
        { role: 'system', content: 'You are Bryar, the study and studio companion inside Seraphiym Studio. Answer plainly and helpfully.' },
        { role: 'user', content: message }
      ]
    })
  });
  return data.choices?.[0]?.message?.content || '';
}

const server = http.createServer(async (req, res) => {
  if (req.method === 'OPTIONS') return send(res, 204, {});
  if (req.method === 'GET' && req.url === '/health') {
    return send(res, 200, { ok: true, keySet: Boolean(API_KEY) });
  }
  if (req.method !== 'POST' || req.url !== '/ask') return send(res, 404, { error: 'Not found' });

  let raw = '';
  req.on('data', chunk => {
    raw += chunk;
    if (raw.length > 65536) req.destroy();
  });
  req.on('end', async () => {
    try {
      const body = JSON.parse(raw || '{}');
      const message = String(body.message || '').trim();
      const deviceId = String(body.deviceId || 'unknown').slice(0, 120);
      if (!message) return send(res, 400, { error: 'Message is empty' });
      if (message.length > MAX_MESSAGE_CHARS) return send(res, 413, { error: 'Message is too long' });
      if (!API_KEY) return send(res, 503, { error: 'AI key is not set on the server yet' });

      const limit = checkLimit(deviceId);
      if (!limit.ok) return send(res, 429, { error: limit.error });

      const answer = PROVIDER === 'openai' ? await askOpenAI(message) : await askGemini(message);
      return send(res, 200, { answer, plan: limit.plan });
    } catch (_) {
      return send(res, 500, { error: 'Server error' });
    }
  });
});

server.listen(PORT, () => {
  console.log(`Seraphiym server listening on ${PORT}`);
});
