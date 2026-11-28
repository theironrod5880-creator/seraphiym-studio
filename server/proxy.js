const http = require('http');

const PORT = Number(process.env.PORT || 8080);
const PROVIDER = (process.env.AI_PROVIDER || 'gemini').toLowerCase();
const API_KEY = process.env.AI_API_KEY || '';
const MODEL = process.env.AI_MODEL || (PROVIDER === 'openai' ? 'gpt-4o-mini' : 'gemini-2.5-flash');
const LIMITS = { free: 5, study: 100, deep: 500 };
const usage = new Map();

function send(res, status, body) {
  const text = JSON.stringify(body);
  res.writeHead(status, {
    'Content-Type': 'application/json',
    'Access-Control-Allow-Origin': '*',
    'Access-Control-Allow-Headers': 'Content-Type',
    'Access-Control-Allow-Methods': 'GET,POST,OPTIONS'
  });
  res.end(text);
}

function today() {
  return new Date().toISOString().slice(0, 10);
}

function checkLimit(deviceId, plan) {
  const key = `${deviceId || 'unknown'}:${today()}`;
  const limit = LIMITS[plan] || LIMITS.free;
  const count = usage.get(key) || 0;
  if (count >= limit) return false;
  usage.set(key, count + 1);
  return true;
}

async function askGemini(message) {
  const url = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(MODEL)}:generateContent`;
  const res = await fetch(url, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'x-goog-api-key': API_KEY
    },
    body: JSON.stringify({
      contents: [{ role: 'user', parts: [{ text: message }] }]
    })
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) throw new Error(data.error?.message || 'Gemini request failed');
  return data.candidates?.[0]?.content?.parts?.map(p => p.text || '').join('') || '';
}

async function askOpenAI(message) {
  const res = await fetch('https://api.openai.com/v1/chat/completions', {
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
  const data = await res.json().catch(() => ({}));
  if (!res.ok) throw new Error(data.error?.message || 'OpenAI request failed');
  return data.choices?.[0]?.message?.content || '';
}

const server = http.createServer(async (req, res) => {
  if (req.method === 'OPTIONS') return send(res, 204, {});
  if (req.method === 'GET' && req.url === '/health') {
    return send(res, 200, { ok: true, provider: PROVIDER, model: MODEL, keySet: Boolean(API_KEY) });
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
      const plan = String(body.plan || 'free').toLowerCase();
      const deviceId = String(body.deviceId || 'unknown');
      if (!message) return send(res, 400, { error: 'Message is empty' });
      if (!API_KEY) return send(res, 503, { error: 'AI key is not set on the server yet' });
      if (!checkLimit(deviceId, plan)) return send(res, 429, { error: 'Daily answer limit reached' });
      const answer = PROVIDER === 'openai' ? await askOpenAI(message) : await askGemini(message);
      return send(res, 200, { answer });
    } catch (err) {
      return send(res, 500, { error: err.message || 'Server error' });
    }
  });
});

server.listen(PORT, () => {
  console.log(`Seraphiym server listening on ${PORT}`);
});
