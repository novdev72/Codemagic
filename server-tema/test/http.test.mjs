import test from 'node:test';
import assert from 'node:assert/strict';
import { generateKeyPairSync } from 'node:crypto';
import { makeServer } from '../server.mjs';
import { verifyGrant } from '../entitlement.mjs';

const { privateKey, publicKey } = generateKeyPairSync('rsa', { modulusLength: 2048 });
async function withServer(get, fn) {
  let acknowledgements = 0;
  const server = makeServer({ packageName: 'id.jeda.kebun', privateKey, get, ack: async () => { acknowledgements++ } });
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
  try { await fn(`http://127.0.0.1:${server.address().port}`, () => acknowledgements); }
  finally { await new Promise(resolve => server.close(resolve)); }
}
const active = () => ({ subscriptionState: 'SUBSCRIPTION_STATE_ACTIVE', lineItems: [{ productId: 'jeda_tema', offerDetails: { basePlanId: 'monthly' }, expiryTime: new Date(Date.now() + 86400000).toISOString() }] });
const post = (base, body, type = 'application/json') => fetch(base + '/v1/play/verify', { method: 'POST', headers: { 'Content-Type': type }, body: typeof body === 'string' ? body : JSON.stringify(body) });
test('HTTP verified grant is acknowledged and RSA signed', async () => withServer(async () => active(), async (base, acks) => {
  const r = await post(base, { purchaseToken: 'valid-token-123456' }); assert.equal(r.status, 200); assert.equal(verifyGrant(await r.json(), publicKey), true); assert.equal(acks(), 1);
}));
test('malformed JSON and missing token rejected without upstream call', async () => withServer(async () => { throw new Error('should not run') }, async base => {
  assert.equal((await post(base, '{')).status, 400); assert.equal((await post(base, {})).status, 400); assert.equal((await post(base, {}, 'text/plain')).status, 415);
}));
test('expired subscription never acknowledged', async () => withServer(async () => ({ subscriptionState: 'SUBSCRIPTION_STATE_EXPIRED' }), async (base, acks) => {
  assert.equal((await post(base, { purchaseToken: 'valid-token-123456' })).status, 403); assert.equal(acks(), 0);
}));
test('upstream credentials failure is transient, not revocation', async () => withServer(async () => { const e = new Error(); e.status = 403; throw e }, async base => {
  assert.equal((await post(base, { purchaseToken: 'valid-token-123456' })).status, 503);
}));
test('unknown purchase token denied', async () => withServer(async () => { const e = new Error(); e.status = 404; throw e }, async base => {
  assert.equal((await post(base, { purchaseToken: 'valid-token-123456' })).status, 403);
}));
