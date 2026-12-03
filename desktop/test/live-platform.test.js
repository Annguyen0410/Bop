'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const platform = require('../src/main/live-platform.js');

const { TYPES } = platform;

test('detects the platform from a pasted link or share sentence', () => {
  assert.equal(platform.detect('watch here: https://vm.tiktok.com/x/ ok'), TYPES.TIKTOK_WEB);
  assert.equal(platform.detect('https://www.tiktok.com/@a/live'), TYPES.TIKTOK_WEB);
  assert.equal(platform.detect('https://www.youtube.com/@kenh/live'), TYPES.YOUTUBE_WEB);
  assert.equal(platform.detect('https://youtu.be/abc'), TYPES.YOUTUBE_WEB);
  assert.equal(platform.detect('https://fb.watch/x'), TYPES.FACEBOOK_WEB);
  assert.equal(platform.detect('https://cdn.example.com/a.m3u8'), TYPES.HLS);
  assert.equal(platform.detect('https://cdn.example.com/a.mpd'), TYPES.DASH);
  assert.equal(platform.detect('https://kick.com/kenh'), TYPES.WEB);
  assert.equal(platform.detect('nothing to see'), null);
});

test('TikTok links keep the Android rules: live paths and share links only', () => {
  assert.deepEqual(platform.validate(TYPES.TIKTOK_WEB, 'https://www.tiktok.com/@creator/live?lang=vi'), {
    url: 'https://www.tiktok.com/@creator/live?lang=vi',
  });
  assert.ok(platform.validate(TYPES.TIKTOK_WEB, 'https://vm.tiktok.com/ZMabc/').url);
  assert.ok(platform.validate(TYPES.TIKTOK_WEB, 'https://www.tiktok.com/t/ZTabc/').url);
  assert.ok(platform.validate(TYPES.TIKTOK_WEB, 'https://www.tiktok.com/@creator').error);
  assert.ok(platform.validate(TYPES.TIKTOK_WEB, 'https://www.tiktok.com/@creator/video/1').error);
  assert.ok(platform.validate(TYPES.TIKTOK_WEB, 'https://example.com/@creator/live').error);
});

test('YouTube and Facebook take their own video/live shapes and refuse foreign hosts', () => {
  assert.ok(platform.validate(TYPES.YOUTUBE_WEB, 'https://www.youtube.com/@kenh/live').url);
  assert.ok(platform.validate(TYPES.YOUTUBE_WEB, 'https://www.youtube.com/watch?v=abc').url);
  assert.ok(platform.validate(TYPES.YOUTUBE_WEB, 'https://youtu.be/abc').url);
  assert.ok(platform.validate(TYPES.YOUTUBE_WEB, 'https://www.youtube.com/@kenh').error);
  assert.ok(platform.validate(TYPES.YOUTUBE_WEB, 'https://www.tiktok.com/@a/live').error);

  assert.ok(platform.validate(TYPES.FACEBOOK_WEB, 'https://www.facebook.com/page/videos/123/').url);
  assert.ok(platform.validate(TYPES.FACEBOOK_WEB, 'https://fb.watch/abc/').url);
  assert.ok(platform.validate(TYPES.FACEBOOK_WEB, 'https://www.facebook.com/share/v/abc/').url);
  assert.ok(platform.validate(TYPES.FACEBOOK_WEB, 'https://www.facebook.com/trang.giai.tri').error);
});

test('unsafe URLs are refused before any platform rule', () => {
  assert.ok(platform.validate(TYPES.HLS, 'ftp://cdn.example.com/a.m3u8').error);
  assert.ok(platform.validate(TYPES.HLS, 'https://user:pass@cdn.example.com/a.m3u8').error);
  assert.ok(platform.validate(TYPES.HLS, 'https://cdn.example.com/my stream.m3u8').error);
  assert.ok(platform.validate(TYPES.WEB, 'http://kick.com/live').error); // https only on the internet
  assert.ok(platform.validate(TYPES.HLS, 'http://localhost:8080/live.m3u8').url);
});

test('a generic web tile accepts any https page and never claims a live status', () => {
  assert.ok(platform.validate(TYPES.WEB, 'https://kick.com/kenh').url);
  assert.equal(platform.defaultLabel(TYPES.WEB, 'https://kick.com/kenh'), 'kick.com · LIVE');
});

test('labels name the channel and stay honest about shared links', () => {
  assert.equal(platform.defaultLabel(TYPES.TIKTOK_WEB, 'https://www.tiktok.com/@creator/live'), '@creator · LIVE');
  assert.equal(platform.defaultLabel(TYPES.TIKTOK_WEB, 'https://vm.tiktok.com/x/'), 'TikTok LIVE · shared link');
  assert.equal(platform.defaultLabel(TYPES.YOUTUBE_WEB, 'https://www.youtube.com/@kenh/live'), '@kenh · LIVE');
  assert.equal(platform.defaultLabel(TYPES.FACEBOOK_WEB, 'https://www.facebook.com/page/live/x'), 'Facebook LIVE');
});

test('login pages are recognised and each platform has its own sign-in and profile', () => {
  assert.ok(platform.isLoginUrl('https://accounts.google.com/ServiceLogin?x'));
  assert.ok(platform.isLoginUrl('https://www.tiktok.com/login?redirect=x'));
  assert.ok(platform.isLoginUrl('https://www.facebook.com/checkpoint/?next=x'));
  assert.ok(!platform.isLoginUrl('https://kick.com/kenh'));
  assert.equal(platform.loginUrl(TYPES.YOUTUBE_WEB), 'https://accounts.google.com/ServiceLogin');
  // One WebView profile per platform: same-platform tiles share one sign-in, platforms stay apart.
  assert.equal(platform.partitionFor(TYPES.TIKTOK_WEB), 'persist:live-tiktok');
  assert.equal(platform.partitionFor(TYPES.YOUTUBE_WEB), 'persist:live-youtube');
  assert.equal(platform.partitionFor(TYPES.WEB), 'persist:live-web');
});