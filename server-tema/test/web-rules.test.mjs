import test from 'node:test';
import assert from 'node:assert/strict';
import { createRequire } from 'node:module';
const { classifyURL, cssFor } = createRequire(import.meta.url)('../../ios/JedaSafari/Resources/feed.js');

for (const [url, app] of [
  ['https://www.instagram.com/', 'instagram'], ['https://www.instagram.com/reels/123/', 'instagram'],
  ['https://m.youtube.com/shorts/abc', 'youtube'], ['https://www.tiktok.com/foryou', 'tiktok'],
  ['https://m.facebook.com/watch/', 'facebook'], ['https://x.com/home', 'x'],
  ['https://www.reddit.com/r/popular/', 'reddit'], ['https://www.threads.com/', 'threads'],
  ['https://www.snapchat.com/spotlight/abc', 'snapchat']
]) test(`feed ${url}`, () => assert.equal(classifyURL(url), app));
for (const url of [
  'https://www.instagram.com/direct/inbox/', 'https://www.instagram.com/direct/t/123/',
  'https://www.youtube.com/watch?v=123', 'https://www.youtube.com/results?search_query=belajar',
  'https://www.tiktok.com/messages', 'https://www.facebook.com/messages/t/123',
  'https://x.com/messages/123', 'https://www.reddit.com/chat/',
  'https://www.threads.com/@user/post/123', 'https://web.snapchat.com/',
  'https://www.instagram.com.evil.example/', 'file:///home', 'javascript:alert(1)', 'not-a-url'
]) test(`allowed path ${url}`, () => assert.equal(classifyURL(url), null));
test('unknown app cannot inject a CSS selector', () => assert.equal(cssFor('body', 'https://x.com/home'), ''));
test('selectors are scoped and do not hide whole body', () => {
  const css = cssFor('instagram', 'https://instagram.com/'); assert.ok(css.includes('data-jeda-feed="instagram"')); assert.equal(css.includes('body'), false);
});
