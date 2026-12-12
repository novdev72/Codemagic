(function (global) {
  'use strict';
  const selectors = {
    instagram: 'main article, main [role="feed"], main a[href^="/reels/"], main a[href="/explore/"]',
    youtube: 'ytd-rich-grid-renderer, ytm-rich-grid-renderer, ytd-reel-shelf-renderer, ytm-reel-shelf-renderer, ytd-shorts, ytm-shorts-lockup-view-model',
    tiktok: '[data-e2e="recommend-list-item-container"], [data-e2e="recommend-list"], [data-e2e="following-list"], [data-e2e="explore-item-list"]',
    facebook: '[role="feed"], [data-pagelet="WatchFeed"], [data-pagelet="Reels"]',
    x: '[data-testid="primaryColumn"] [aria-label*="Timeline"], [data-testid="primaryColumn"] [aria-label*="Linimasa"]',
    reddit: 'shreddit-feed, [data-testid="post-container"], .Post',
    threads: 'main [role="feed"], [data-pressable-container="true"] article',
    snapchat: '[data-testid="spotlight-feed"], [data-testid="discover-feed"]'
  };
  function classifyURL(input) {
    let u; try { u = new URL(input); } catch { return null; }
    if (!['https:', 'http:'].includes(u.protocol)) return null;
    const h = u.hostname.toLowerCase(), p = u.pathname.replace(/\/+$/, '') || '/';
    const domain = d => h === d || h.endsWith('.' + d);
    if (domain('instagram.com')) return /^\/(?:reels?|explore|stories)(?:\/|$)/.test(p) || p === '/' ? 'instagram' : null;
    if (domain('youtube.com')) return p === '/' || /^\/shorts(?:\/|$)/.test(p) || p === '/feed/trending' ? 'youtube' : null;
    if (domain('tiktok.com')) return /^\/(?:foryou|following|explore)(?:\/|$)/.test(p) || p === '/' ? 'tiktok' : null;
    if (domain('facebook.com')) return /^\/(?:watch|reels?|home.php)(?:\/|$)/.test(p) || p === '/' ? 'facebook' : null;
    if (domain('x.com') || domain('twitter.com')) return p === '/' || /^\/(?:home|explore)(?:\/|$)/.test(p) ? 'x' : null;
    if (domain('reddit.com')) return p === '/' || /^\/r\/(?:all|popular)(?:\/|$)/.test(p) ? 'reddit' : null;
    if (domain('threads.net') || domain('threads.com')) return p === '/' || /^\/(?:for-you|following)(?:\/|$)/.test(p) ? 'threads' : null;
    if (domain('snapchat.com')) return /^\/(?:spotlight|discover)(?:\/|$)/.test(p) ? 'snapchat' : null;
    return null;
  }
  function cssFor(app, url) {
    if (!Object.hasOwn(selectors, app)) return '';
    let selected = selectors[app];
    // Dedicated video-feed pages can be hidden while site navigation stays outside main.
    const p = new URL(url).pathname;
    if ((app === 'instagram' && /^\/(?:reels?|explore|stories)(?:\/|$)/.test(p)) ||
        (app === 'youtube' && /^\/shorts(?:\/|$)/.test(p)) ||
        (app === 'snapchat' && /^\/(?:spotlight|discover)(?:\/|$)/.test(p))) selected += ', main';
    return selected.split(',').map(x => `html[data-jeda-feed="${app}"] ${x.trim()}`).join(',') + ' { display: none !important; }';
  }
  global.JedaRules = { classifyURL, cssFor };
  if (typeof module !== 'undefined') module.exports = global.JedaRules;
  if (typeof document === 'undefined') return;

  let status = { enabled: false, apps: [], expiresAt: 0 }, style, banner;
  function apply() {
    if (!document.documentElement) return;
    const app = classifyURL(location.href);
    const active = status.enabled && (!status.expiresAt || Date.now() < status.expiresAt) && status.apps.includes(app);
    if (!active) {
      document.documentElement.removeAttribute('data-jeda-feed');
      style?.remove(); style = undefined; banner?.remove(); banner = undefined; return;
    }
    document.documentElement.setAttribute('data-jeda-feed', app);
    if (!style) { style = document.createElement('style'); style.id = 'jeda-feed-style'; (document.head || document.documentElement).appendChild(style); }
    const css = cssFor(app, location.href); if (style.textContent !== css) style.textContent = css;
    if (document.body && !banner) {
      banner = document.createElement('aside'); banner.setAttribute('role', 'status');
      banner.textContent = 'Ⅱ Jeda · Feed disembunyikan';
      banner.style.cssText = 'position:fixed;left:50%;bottom:88px;transform:translateX(-50%);z-index:2147483647;pointer-events:none;padding:12px 18px;border-radius:24px;background:#5653d9;color:#fff;font:600 13px system-ui;box-shadow:0 4px 20px #0002;white-space:nowrap';
      document.body.appendChild(banner);
    }
  }
  async function refresh() {
    try { status = await browser.runtime.sendMessage({ type: 'jeda.status' }); }
    catch { status = { enabled: false, apps: [], expiresAt: 0 }; }
    if (!status || !Array.isArray(status.apps)) status = { enabled: false, apps: [], expiresAt: 0 };
    apply();
  }
  // A URL check handles SPA navigation without inspecting text or sending visited URLs.
  setInterval(apply, 500);
  setInterval(refresh, 15000);
  global.addEventListener('pageshow', refresh);
  global.addEventListener('visibilitychange', () => { if (!document.hidden) refresh(); });
  refresh();
})(globalThis);
