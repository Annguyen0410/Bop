'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const path = require('node:path');
const { EventEmitter } = require('node:events');
const { pathToFileURL } = require('node:url');
const { isLocalRendererUrl, guardLocalRenderer } = require('../src/main/local-window.js');

const renderer = path.join(__dirname, '..', 'src', 'renderer');

test('only renderer files are local renderer URLs', () => {
  const index = pathToFileURL(path.join(renderer, 'index.html')).href;
  assert.strictEqual(isLocalRendererUrl(index, renderer), true);
  assert.strictEqual(isLocalRendererUrl(`${index}#alerts`, renderer), true, 'same page with a hash');
  assert.strictEqual(isLocalRendererUrl('https://example.com/', renderer), false);
  assert.strictEqual(isLocalRendererUrl('http://localhost/index.html', renderer), false);
  assert.strictEqual(isLocalRendererUrl('javascript:alert(1)', renderer), false);
  assert.strictEqual(isLocalRendererUrl(pathToFileURL(path.join(__dirname, '..', 'src', 'main', 'main.js')).href, renderer), false);
  assert.strictEqual(isLocalRendererUrl(pathToFileURL(path.join(renderer, '..', 'renderer2', 'index.html')).href, renderer), false);
  assert.strictEqual(isLocalRendererUrl('not a url', renderer), false);
});

test('navigation to anything except the renderer is cancelled and window.open is denied', () => {
  function fakeContents() {
    const emitter = new EventEmitter();
    emitter.windowOpen = null;
    emitter.setWindowOpenHandler = (handler) => { emitter.windowOpen = handler; };
    return emitter;
  }
  const contents = fakeContents();
  guardLocalRenderer(contents, renderer);

  const navigate = (url) => {
    let prevented = false;
    const event = { preventDefault: () => { prevented = true; } };
    contents.emit('will-navigate', event, url);
    return prevented;
  };
  const redirect = (url, isMainFrame = true) => {
    let prevented = false;
    const event = { preventDefault: () => { prevented = true; } };
    contents.emit('will-redirect', event, url, false, isMainFrame);
    return prevented;
  };

  const index = pathToFileURL(path.join(renderer, 'index.html')).href;
  assert.strictEqual(navigate(index), false, 'reloading the dashboard is allowed');
  assert.strictEqual(navigate('https://example.com/'), true, 'a remote page cannot replace the dashboard');
  assert.strictEqual(navigate(pathToFileURL(path.join(__dirname, '..', 'src', 'main', 'preload.js')).href), true);
  assert.strictEqual(redirect('https://example.com/'), true, 'a main-frame redirect out of the renderer is cancelled');
  assert.strictEqual(redirect('https://example.com/', false), false, 'subframe redirects are not main-frame navigation');
  assert.deepStrictEqual(contents.windowOpen({ url: 'https://example.com/' }), { action: 'deny' });
});
