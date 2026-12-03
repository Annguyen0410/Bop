'use strict';

/**
 * The text-level rules of the multi-live grid, shared in behaviour with the Android `:live` module:
 * which platform a pasted link is for, whether the link is a live page at all, what to call the tile,
 * and where that platform's sign-in page is. Pure strings in, plain objects out — no Electron, so the
 * whole rule set is unit-testable and pinned.
 *
 * The rule of the feature holds here too: this reads URLs, never streams. No platform's video is ever
 * extracted or intercepted; a web tile plays the official page itself.
 */

const TYPES = {
  TIKTOK_WEB: 'TIKTOK_WEB',
  YOUTUBE_WEB: 'YOUTUBE_WEB',
  FACEBOOK_WEB: 'FACEBOOK_WEB',
  WEB: 'WEB',
  HLS: 'HLS',
  DASH: 'DASH',
};

// The order the picker shows, same as the Android dialog.
const CHOICES = [
  TYPES.TIKTOK_WEB, TYPES.YOUTUBE_WEB, TYPES.FACEBOOK_WEB, TYPES.WEB, TYPES.HLS, TYPES.DASH,
];

const TITLES = {
  TIKTOK_WEB: 'TikTok · official live page',
  YOUTUBE_WEB: 'YouTube · official live page',
  FACEBOOK_WEB: 'Facebook · official video/live page',
  WEB: 'Any web page · Instagram, Kick, Twitch…',
  HLS: 'HLS · native player',
  DASH: 'DASH · native player',
};

const LOGIN_URLS = {
  TIKTOK_WEB: 'https://www.tiktok.com/login',
  YOUTUBE_WEB: 'https://accounts.google.com/ServiceLogin',
  FACEBOOK_WEB: 'https://www.facebook.com/login',
};

const URL_PATTERN = /https?:\/\/[^\s<>"']+/i;

/** The first URL inside whatever the user pasted (share sheets copy whole sentences). */
function extractUrl(raw) {
  const text = String(raw || '').trim();
  if (!text) return null;
  const match = text.match(URL_PATTERN);
  if (match) return match[0].replace(/[.,)\]}'"!;]+$/, '');
  return /\s/.test(text) ? null : text;
}

const hostOf = (url) => {
  try { return new URL(url).hostname.toLowerCase(); } catch (_) { return ''; }
};

const pathOf = (url) => {
  try { return new URL(url).pathname.toLowerCase(); } catch (_) { return ''; }
};

/**
 * The platform a pasted link is for. The picker pre-selects this and a manual choice afterwards
 * always wins — detection is a convenience, never an override.
 */
function detect(raw) {
  const candidate = extractUrl(raw);
  if (!candidate) return null;
  const host = hostOf(candidate);
  const path = pathOf(candidate);
  if (host === 'tiktok.com' || host.endsWith('.tiktok.com')) return TYPES.TIKTOK_WEB;
  if (host === 'youtube.com' || host.endsWith('.youtube.com') || host === 'youtu.be') return TYPES.YOUTUBE_WEB;
  if (host === 'facebook.com' || host.endsWith('.facebook.com') || host === 'fb.watch' || host === 'fb.me') return TYPES.FACEBOOK_WEB;
  if (path.endsWith('.m3u8')) return TYPES.HLS;
  if (path.endsWith('.mpd')) return TYPES.DASH;
  return TYPES.WEB;
}

function validate(type, raw) {
  const candidate = extractUrl(raw);
  if (!candidate) {
    return { error: String(raw || '').trim()
      ? 'No URL found in what you pasted.'
      : 'Paste a live link first.' };
  }
  if (/\s/.test(candidate)) return { error: 'A URL cannot contain spaces.' };
  let uri;
  try { uri = new URL(candidate); } catch (_) { return { error: 'That is not a valid URL.' }; }
  if (uri.username || uri.password) return { error: 'A URL cannot contain sign-in information.' };
  const scheme = uri.protocol.replace(':', '').toLowerCase();
  if (scheme !== 'http' && scheme !== 'https') return { error: 'Only http and https URLs are supported.' };
  const host = uri.hostname.toLowerCase();
  if (!host || (!host.includes('.') && host !== 'localhost' && host !== '127.0.0.1')) {
    return { error: 'The URL is missing a valid domain.' };
  }
  if (scheme === 'http' && host !== 'localhost' && host !== '127.0.0.1') {
    return { error: 'Use https:// for internet streams (http is for local servers only).' };
  }

  const path = uri.pathname.toLowerCase();
  const segments = uri.pathname.split('/').filter(Boolean);
  switch (type) {
    case TYPES.TIKTOK_WEB: {
      if (host !== 'tiktok.com' && !host.endsWith('.tiktok.com')) {
        return { error: 'This tile takes tiktok.com links only. Paste https://www.tiktok.com/@name/live' };
      }
      const livePath = segments.length >= 2 && segments[0].startsWith('@') && segments[0].length > 1
        && segments[1].toLowerCase() === 'live';
      const shortHost = host === 'vm.tiktok.com' || host === 'vt.tiktok.com';
      const shortPath = segments.length >= 2 && segments[0].toLowerCase() === 't';
      if (livePath || shortHost || shortPath) return { url: uri.toString() };
      return { error: 'That is not a live link. Use https://www.tiktok.com/@name/live or a shared TikTok link.' };
    }
    case TYPES.YOUTUBE_WEB: {
      const isYouTube = host === 'youtube.com' || host.endsWith('.youtube.com') || host === 'youtu.be';
      if (!isYouTube) return { error: 'This tile takes YouTube links only. Paste https://www.youtube.com/@channel/live' };
      const livePath = segments.length >= 2 && segments[0].startsWith('@') && segments[1].toLowerCase() === 'live';
      const watch = segments.length >= 1 && ['watch', 'live', 'shorts'].includes(segments[0].toLowerCase());
      if (livePath || watch || host === 'youtu.be') return { url: uri.toString() };
      return { error: 'That is not a YouTube video or live link. Use https://www.youtube.com/@channel/live' };
    }
    case TYPES.FACEBOOK_WEB: {
      const isFacebook = host === 'facebook.com' || host.endsWith('.facebook.com') || host === 'fb.watch' || host === 'fb.me';
      if (!isFacebook) return { error: 'This tile takes Facebook links only. Paste a video/live link or an fb.watch share link.' };
      const shareHost = host === 'fb.watch' || host === 'fb.me';
      const videoPath = segments.some((part) => ['videos', 'video', 'watch', 'reel', 'reels', 'live', 'share', 'posts']
        .includes(part.toLowerCase()));
      if (shareHost || videoPath) return { url: uri.toString() };
      return { error: 'That is not a Facebook video or live link. Use facebook.com/…/videos/… or an fb.watch/… link.' };
    }
    case TYPES.WEB:
      // Any page at all (Instagram, Kick, Twitch…). The tile shows "page loaded" and never guesses
      // a live status it cannot verify.
      return { url: uri.toString() };
    case TYPES.HLS:
      if (!path.endsWith('.m3u8')) return { error: 'An HLS source needs a URL ending in .m3u8' };
      return { url: uri.toString() };
    case TYPES.DASH:
      if (!path.endsWith('.mpd')) return { error: 'A DASH source needs a URL ending in .mpd' };
      return { url: uri.toString() };
    default:
      return { error: 'Unknown source type.' };
  }
}

/** The tile's default name: the channel/page it points at, honest about share links. */
function defaultLabel(type, url) {
  const segments = pathOf(url).split('/').filter(Boolean);
  switch (type) {
    case TYPES.TIKTOK_WEB:
      if (segments[0] && segments[0].startsWith('@') && segments[1] === 'live') return `${segments[0]} · LIVE`;
      return isShareLink(type, url) ? 'TikTok LIVE · shared link' : 'TikTok LIVE';
    case TYPES.YOUTUBE_WEB:
      if (segments[0] && segments[0].startsWith('@') && segments[1] === 'live') return `${segments[0]} · LIVE`;
      return isShareLink(type, url) ? 'YouTube · shared link' : 'YouTube LIVE';
    case TYPES.FACEBOOK_WEB:
      if (isShareLink(type, url)) return 'Facebook · shared link';
      return pathOf(url).includes('/live') ? 'Facebook LIVE' : 'Facebook video';
    case TYPES.HLS: return 'HLS';
    case TYPES.DASH: return 'DASH';
    default: {
      const host = hostOf(url);
      return host ? `${host} · LIVE` : 'Web page';
    }
  }
}

/** The share/short links of each platform (vm.tiktok.com, youtu.be, fb.watch…). */
function isShareLink(type, url) {
  const host = hostOf(url);
  const segments = pathOf(url).split('/').filter(Boolean);
  switch (type) {
    case TYPES.TIKTOK_WEB:
      return host === 'vm.tiktok.com' || host === 'vt.tiktok.com'
        || (segments.length >= 2 && segments[0].toLowerCase() === 't');
    case TYPES.YOUTUBE_WEB:
      return host === 'youtu.be' || (segments[0] || '').toLowerCase() === 'shorts';
    case TYPES.FACEBOOK_WEB:
      return host === 'fb.watch' || host === 'fb.me' || (segments[0] || '').toLowerCase() === 'share';
    default:
      return false;
  }
}

/** Whether the current page is a sign-in page of the platform or its login provider (Google…). */
function isLoginUrl(url) {
  const host = hostOf(url);
  const path = pathOf(url);
  if (host === 'accounts.google.com') return true;
  if ((host === 'facebook.com' || host.endsWith('.facebook.com'))
    && (path.includes('/login') || path.includes('/checkpoint') || path.includes('/recover'))) return true;
  return path.includes('/login') || path.includes('/signin') || path.includes('/signup')
    || path.startsWith('/passport') || path.includes('/auth/') || path.includes('/oauth/')
    || path.includes('captcha') || path.includes('/verify') || path.includes('/checkpoint');
}

/** Whether a finished page is the platform's own domain (not a third-party auth page). */
function isPlatformUrl(type, url) {
  const host = hostOf(url);
  switch (type) {
    case TYPES.TIKTOK_WEB: return host === 'tiktok.com' || host.endsWith('.tiktok.com');
    case TYPES.YOUTUBE_WEB: return host === 'youtube.com' || host.endsWith('.youtube.com') || host === 'youtu.be';
    case TYPES.FACEBOOK_WEB: return host === 'facebook.com' || host.endsWith('.facebook.com')
      || host === 'fb.watch' || host === 'fb.me';
    default: return true;
  }
}

/**
 * Whether a finished page is the platform's live page. A tile never claims more than this: it
 * knows the page loaded, not that video is actually flowing.
 */
function isLivePageUrl(type, url) {
  const segments = pathOf(url).split('/').filter(Boolean);
  switch (type) {
    case TYPES.TIKTOK_WEB:
    case TYPES.YOUTUBE_WEB:
      return segments.length >= 2 && segments[0].startsWith('@') && segments[1] === 'live';
    case TYPES.FACEBOOK_WEB: {
      const path = pathOf(url);
      return path.includes('/live') || path.includes('/videos/') || path.includes('/watch');
    }
    case TYPES.WEB:
      // A generic tile reports "page loaded" and nothing more — see the dashboard's wording.
      return true;
    default:
      return false;
  }
}

/** The official sign-in page of a platform, opened in the tile itself when the user asks. */
const loginUrl = (type) => LOGIN_URLS[type] || LOGIN_URLS.TIKTOK_WEB;

/** One WebView profile per platform: tiles of the same platform share one sign-in. */
const partitionFor = (type) => `persist:live-${String(type || 'WEB').toLowerCase().replace(/_web$/, '')}`;

module.exports = {
  TYPES, CHOICES, TITLES, extractUrl, detect, validate, defaultLabel,
  isShareLink, isLoginUrl, isLivePageUrl, isPlatformUrl, loginUrl, partitionFor,
};