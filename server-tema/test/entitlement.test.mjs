import test from 'node:test';
import assert from 'node:assert/strict';
import { generateKeyPairSync } from 'node:crypto';
import { grantFromPlay, signGrant, verifyGrant } from '../entitlement.mjs';

const now = 1800000000000;
const valid = { subscriptionState: 'SUBSCRIPTION_STATE_ACTIVE', lineItems: [{ productId: 'jeda_tema', offerDetails: { basePlanId: 'monthly' }, expiryTime: new Date(now + 7200000).toISOString() }] };
const args = { packageName: 'id.jeda.kebun', token: 'valid-purchase-token', now };
test('active purchase grants a signed-bound product and token', () => {
  const grant = grantFromPlay(valid, args); assert.equal(grant.active, true); assert.equal(grant.tokenHash.length, 64); assert.equal(grant.validUntil, now + 7200000);
});
for (const state of ['SUBSCRIPTION_STATE_PENDING', 'SUBSCRIPTION_STATE_ON_HOLD', 'SUBSCRIPTION_STATE_PAUSED', 'SUBSCRIPTION_STATE_EXPIRED', 'SUBSCRIPTION_STATE_PENDING_PURCHASE_CANCELED', 'UNKNOWN']) {
  test(`${state} never grants access`, () => assert.equal(grantFromPlay({ ...valid, subscriptionState: state }, args), null));
}
for (const state of ['SUBSCRIPTION_STATE_CANCELED', 'SUBSCRIPTION_STATE_IN_GRACE_PERIOD']) {
  test(`${state} retains access until paid-through expiry`, () => assert.ok(grantFromPlay({ ...valid, subscriptionState: state }, args)));
}
test('expiry is exclusive', () => assert.equal(grantFromPlay({ ...valid, lineItems: [{ ...valid.lineItems[0], expiryTime: new Date(now).toISOString() }] }, args), null));
test('wrong product rejected', () => assert.equal(grantFromPlay({ ...valid, lineItems: [{ ...valid.lineItems[0], productId: 'someone_else' }] }, args), null));
test('unknown base plan rejected', () => assert.equal(grantFromPlay({ ...valid, lineItems: [{ ...valid.lineItems[0], offerDetails: { basePlanId: 'fake' } }] }, args), null));
test('bad date rejected', () => assert.equal(grantFromPlay({ ...valid, lineItems: [{ ...valid.lineItems[0], expiryTime: 'invalid' }] }, args), null));
test('offline grant never exceeds 24 hours', () => {
  const g = grantFromPlay({ ...valid, lineItems: [{ ...valid.lineItems[0], expiryTime: new Date(now + 100 * 86400000).toISOString() }] }, args);
  assert.equal(g.validUntil, now + 86400000);
});
test('tampered signature fails verification', () => {
  const { privateKey, publicKey } = generateKeyPairSync('rsa', { modulusLength: 2048 });
  const envelope = signGrant(grantFromPlay(valid, args), privateKey); assert.equal(verifyGrant(envelope, publicKey), true);
  envelope.payload = Buffer.from('{"active":true,"forged":true}').toString('base64url'); assert.equal(verifyGrant(envelope, publicKey), false);
});
