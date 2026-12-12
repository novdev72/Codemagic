import { createHash, sign, verify } from 'node:crypto';

const eligible = new Set(['SUBSCRIPTION_STATE_ACTIVE', 'SUBSCRIPTION_STATE_IN_GRACE_PERIOD', 'SUBSCRIPTION_STATE_CANCELED']);
export function grantFromPlay(subscription, { packageName, token, now = Date.now() }) {
  if (!eligible.has(subscription.subscriptionState)) return null;
  const items = (subscription.lineItems ?? []).filter(x => x.productId === 'jeda_tema'
    && x.offerDetails?.basePlanId === 'monthly'
    && Number.isFinite(Date.parse(x.expiryTime)) && Date.parse(x.expiryTime) > now);
  if (!items.length) return null;
  const expiresAt = Math.max(...items.map(x => Date.parse(x.expiryTime)));
  return {
    active: true, packageName, productId: 'jeda_tema',
    tokenHash: createHash('sha256').update(token).digest('hex'),
    issuedAt: now, expiresAt, validUntil: Math.min(expiresAt, now + 24 * 3600000)
  };
}
export function signGrant(grant, privateKey) {
  const payload = Buffer.from(JSON.stringify(grant)).toString('base64url');
  return { payload, signature: sign('RSA-SHA256', Buffer.from(payload), privateKey).toString('base64url') };
}
export function verifyGrant(envelope, publicKey) {
  return verify('RSA-SHA256', Buffer.from(envelope.payload), publicKey, Buffer.from(envelope.signature, 'base64url'));
}
