import { readFile } from 'node:fs/promises';
import { createSign } from 'node:crypto';

let cached;
async function fetchJSON(url, init) {
  const response = await fetch(url, { ...init, signal: AbortSignal.timeout(15000), redirect: 'error' });
  if (!response.ok) {
    const err = new Error('Upstream verification failed');
    err.status = response.status; throw err; // Never log token, body, or URL.
  }
  return response.json();
}
async function accessToken() {
  if (cached && cached.until > Date.now() + 60000) return cached.value;
  const path = process.env.GOOGLE_APPLICATION_CREDENTIALS;
  if (!path) throw new Error('Missing service-account configuration');
  const account = JSON.parse(await readFile(path, 'utf8'));
  const now = Math.floor(Date.now() / 1000);
  const header = Buffer.from(JSON.stringify({ alg: 'RS256', typ: 'JWT' })).toString('base64url');
  const payload = Buffer.from(JSON.stringify({ iss: account.client_email, scope: 'https://www.googleapis.com/auth/androidpublisher', aud: 'https://oauth2.googleapis.com/token', iat: now, exp: now + 3600 })).toString('base64url');
  const input = `${header}.${payload}`;
  const signature = createSign('RSA-SHA256').update(input).sign(account.private_key, 'base64url');
  const data = await fetchJSON('https://oauth2.googleapis.com/token', {
    method: 'POST', headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams({ grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer', assertion: `${input}.${signature}` })
  });
  if (!data.access_token) throw new Error('OAuth token unavailable');
  cached = { value: data.access_token, until: Date.now() + Number(data.expires_in ?? 3600) * 1000 };
  return cached.value;
}
export async function getSubscription(packageName, token) {
  const bearer = await accessToken();
  return fetchJSON(`https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${encodeURIComponent(packageName)}/purchases/subscriptionsv2/tokens/${encodeURIComponent(token)}`, {
    headers: { Authorization: `Bearer ${bearer}` }
  });
}
export async function acknowledge(packageName, token, subscription) {
  if (subscription.acknowledgementState === 'ACKNOWLEDGEMENT_STATE_ACKNOWLEDGED') return;
  const bearer = await accessToken();
  const response = await fetch(`https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${encodeURIComponent(packageName)}/purchases/subscriptions/jeda_tema/tokens/${encodeURIComponent(token)}:acknowledge`, {
    method: 'POST', signal: AbortSignal.timeout(15000), redirect: 'error',
    headers: { Authorization: `Bearer ${bearer}`, 'Content-Type': 'application/json' }, body: '{}'
  });
  if (!response.ok) throw new Error('Acknowledgement unavailable');
}
