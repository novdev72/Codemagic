import { createServer } from 'node:http';
import { readFile } from 'node:fs/promises';
import { createPrivateKey } from 'node:crypto';
import { grantFromPlay, signGrant } from './entitlement.mjs';
import { getSubscription, acknowledge } from './play.mjs';

export function makeServer({ packageName, privateKey, get = getSubscription, ack = acknowledge, clock = Date.now }) {
  const attempts = new Map();
  let inFlight = 0;
  return createServer(async (req, res) => {
    const reply = (status, body) => {
      res.writeHead(status, { 'Content-Type': 'application/json', 'Cache-Control': 'no-store', 'X-Content-Type-Options': 'nosniff' });
      res.end(JSON.stringify(body));
    };
    if (req.method === 'GET' && req.url === '/health') return reply(200, { status: 'ok', service: 'jeda-verifier' });
    if (req.method !== 'POST' || req.url !== '/v1/play/verify') return reply(404, { error: 'not_found' });
    // Bound memory and work; also configure per-client WAF rate limits at the HTTPS proxy.
    const now = clock(), ip = req.socket.remoteAddress;
    for (const [key, entry] of attempts) if (now >= entry.until) attempts.delete(key);
    if (attempts.size > 10000 || inFlight >= 50) return reply(503, { error: 'busy' });
    const limit = attempts.get(ip) ?? { count: 0, until: now + 60000 };
    attempts.set(ip, limit);
    if (++limit.count > 60) return reply(429, { error: 'rate_limited' });
    if (!(req.headers['content-type'] ?? '').startsWith('application/json')) return reply(415, { error: 'json_required' });
    inFlight++;
    try {
      let size = 0; const chunks = [];
      for await (const chunk of req) {
        size += chunk.length;
        if (size > 12000) { reply(413, { error: 'request_too_large' }); req.resume(); return; }
        chunks.push(chunk);
      }
      let input;
      try { input = JSON.parse(Buffer.concat(chunks).toString('utf8')); } catch { return reply(400, { error: 'invalid_json' }); }
      const token = input?.purchaseToken;
      if (typeof token !== 'string' || token.length < 10 || token.length > 8000 || /[\s\x00-\x1f]/.test(token)) return reply(400, { error: 'invalid_token' });
      let subscription;
      try { subscription = await get(packageName, token); }
      catch (error) {
        // 401/403 indicate a server credential problem, not an expired customer entitlement.
        return reply(error.status === 404 || error.status === 410 ? 403 : 503, { error: error.status === 404 || error.status === 410 ? 'inactive' : 'verification_unavailable' });
      }
      const grant = grantFromPlay(subscription, { packageName, token, now: clock() });
      if (!grant) return reply(403, { error: 'inactive' });
      await ack(packageName, token, subscription);
      return reply(200, signGrant(grant, privateKey));
    } catch {
      return reply(503, { error: 'verification_unavailable' });
    } finally { inFlight--; }
  });
}

if (process.argv[1] && import.meta.url === new URL(`file://${process.argv[1]}`).href) {
  const packageName = process.env.ANDROID_PACKAGE ?? 'id.jeda.kebun';
  if (!process.env.ENTITLEMENT_PRIVATE_KEY_FILE || !process.env.GOOGLE_APPLICATION_CREDENTIALS) throw new Error('Set ENTITLEMENT_PRIVATE_KEY_FILE and GOOGLE_APPLICATION_CREDENTIALS before starting.');
  const privateKey = createPrivateKey(await readFile(process.env.ENTITLEMENT_PRIVATE_KEY_FILE));
  const server = makeServer({ packageName, privateKey });
  server.requestTimeout = 20000; server.headersTimeout = 10000; server.maxHeadersCount = 40;
  server.listen(Number(process.env.PORT ?? 8080), process.env.BIND_ADDRESS ?? '127.0.0.1', () => console.log('Jeda verifier listening. No purchase tokens are logged.'));
}
