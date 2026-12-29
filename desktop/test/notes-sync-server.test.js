'use strict';

/**
 * The notes server as a network citizen: where it listens, how much it accepts, and that the wire the
 * Android client speaks is unchanged.
 *
 * Two changes are pinned here. The listener binds loopback plus this machine's private interfaces and
 * refuses a public bind outright, so the port is not reachable from outside the local network whatever
 * the peer check does. And connections are bounded per peer and in total, so a process that opens
 * sockets in a loop is dropped rather than served. Neither touches a frame, a nonce, the key derivation
 * or the pairing code — the last test in this file seals a request the way the Android client does and
 * opens it here, which is what keeps that promise honest.
 */

const test = require('node:test');
const assert = require('node:assert');
const crypto = require('node:crypto');
const net = require('node:net');

const notes = require('../src/main/notes-sync.js');

const token = 'a'.repeat(64);
const quiet = { getNotes: () => [], onNotes: () => {} };

test('the listener binds loopback and private interfaces, never everything', async (context) => {
  const server = notes.createServer({ token, port: 0, ...quiet });
  context.after(() => server.close());
  const address = await server.start();
  assert.ok(address.hosts.includes('127.0.0.1'), 'the desktop syncs with itself over loopback');
  for (const host of address.hosts) {
    assert.ok(notes.isPrivatePeer(host), `${host} is a private address`);
    assert.notStrictEqual(host, '0.0.0.0', 'the port must not be reachable outside the local network');
  }
  assert.deepStrictEqual(address.hosts, notes.listenHosts());
});

test('a public bind is refused instead of served', () => {
  for (const hosts of [['8.8.8.8'], ['127.0.0.1', '93.184.216.34'], ['0.0.0.0']]) {
    assert.throws(() => notes.createServer({ token, port: 0, hosts, ...quiet }),
      /private addresses only/, hosts.join(','));
  }
  assert.throws(() => notes.createServer({ token, port: 0, host: '0.0.0.0', ...quiet }), /private addresses only/);
});

test('admission is bounded per peer, in total, and gives the slot back', () => {
  const admission = notes.connectionAdmission({ windowMs: 60_000, perPeer: 2, maxConcurrent: 3 });
  assert.strictEqual(admission.admit('192.168.1.5'), true);
  assert.strictEqual(admission.admit('192.168.1.5'), true);
  assert.strictEqual(admission.admit('192.168.1.5'), false, 'the third connection from one peer is refused');
  assert.strictEqual(admission.admit('192.168.1.7'), true, 'another peer is still welcome');
  assert.strictEqual(admission.admit('192.168.1.8'), false, 'and the concurrent ceiling holds');
  admission.release();
  admission.release();
  assert.strictEqual(admission.admit('192.168.1.8'), true, 'a released slot is usable again');
  assert.strictEqual(admission.open, 2, 'two released, one admitted: the count tracks what is open');
});

test('the rolling window forgets old connections', () => {
  const admission = notes.connectionAdmission({ windowMs: 30, perPeer: 1, maxConcurrent: 8 });
  assert.strictEqual(admission.admit('192.168.1.5'), true);
  assert.strictEqual(admission.admit('192.168.1.5'), false);
  return new Promise((resolve) => setTimeout(() => {
    assert.strictEqual(admission.admit('192.168.1.5'), true, 'after the window a peer is a new visitor');
    resolve();
  }, 45));
});

test('a peer that opens sockets in a loop is dropped, and a normal sync still works', async (context) => {
  let stored = [];
  const server = notes.createServer({
    token, port: 0, host: '127.0.0.1', ...quiet,
    getNotes: () => stored,
    onNotes: (value) => { stored = value; },
    limits: { windowMs: 60_000, perPeer: 2, maxConcurrent: 8 },
  });
  context.after(() => server.close());
  const address = await server.start();

  const first = await notes.syncWithDesktop('127.0.0.1', address.port, token, []);
  assert.ok(Array.isArray(first), 'the first sync is answered');

  let refused = 0;
  for (let attempt = 0; attempt < 3; attempt += 1) {
    try {
      await notes.syncWithDesktop('127.0.0.1', address.port, token, []);
    } catch (_) {
      refused += 1;
    }
  }
  assert.ok(refused >= 1, 'connections beyond the window are not served');
});

test('a mirrored phone notice crosses as a label and a count — message text is not even in the shape', () => {
  assert.deepStrictEqual(notes.normalizeMirror({ appSpace: 'Work', label: 'Account B', count: 3 }),
    { appSpace: 'Work', label: 'Account B', count: 3 });
  assert.strictEqual(notes.normalizeMirror({ appSpace: 'Work', label: 'Account B', count: 3, text: 'hi from Bob' }).text,
    undefined, 'there is no text field to leak');
  assert.strictEqual(notes.normalizeMirror({ appSpace: 'Work', label: '   ', count: 3 }), null, 'a nameless account is not a notice');
  assert.strictEqual(notes.normalizeMirror({ appSpace: 'Work', label: 'Account B', count: 0 }), null, 'zero unread is not a notice');
  assert.strictEqual(notes.normalizeMirror({ appSpace: 'Work', label: 'Account B', count: 10_000 }), null, 'a count that cannot be real is refused');
  assert.strictEqual(notes.normalizeMirror('mirror'), null);
  const long = notes.normalizeMirror({ appSpace: 'x'.repeat(500), label: 'y'.repeat(500), count: 2 });
  assert.strictEqual(long.label.length, 80, 'names are truncated to what a tray can show');
});

test('the mirror action reaches the desktop handler, and nothing invalid does', async (context) => {
  const seen = [];
  const server = notes.createServer({
    token, port: 0, host: '127.0.0.1', ...quiet,
    onMirror: (mirror) => seen.push(mirror),
  });
  context.after(() => server.close());
  const address = await server.start();

  const ask = (payload) => new Promise((resolve, reject) => {
    const socket = net.connect(address.port, '127.0.0.1', () => {
      socket.write(`${notes.seal(token, { action: 'mirror', mirror: payload })}\n`);
    });
    let frame = '';
    socket.on('data', (chunk) => {
      frame += chunk.toString('utf8');
      const newline = frame.indexOf('\n');
      if (newline < 0) return;
      socket.end();
      try { resolve(notes.open(token, frame.slice(0, newline))); } catch (error) { reject(error); }
    });
    socket.on('error', reject);
  });

  assert.deepStrictEqual(await ask({ appSpace: 'Work', label: 'Account B', count: 3 }), { ok: true });
  assert.deepStrictEqual(seen, [{ appSpace: 'Work', label: 'Account B', count: 3 }], 'the handler saw the phone notice');
  assert.ok((await ask({ appSpace: 'Work', label: 'Account B', count: 0 })).error, 'an impossible count is refused');
  assert.ok((await ask({ appSpace: 'Work', label: '', count: 2 })).error, 'a nameless account is refused');
  assert.deepStrictEqual(seen.length, 1, 'nothing invalid reached the desktop');

  // A desktop that did not ask for mirrors gets the same refusal as a malformed request.
  const mute = notes.createServer({ token, port: 0, host: '127.0.0.1', ...quiet });
  context.after(() => mute.close());
  const muteAddress = await mute.start();
  const refused = await new Promise((resolve, reject) => {
    const socket = net.connect(muteAddress.port, '127.0.0.1', () => {
      socket.write(`${notes.seal(token, { action: 'mirror', mirror: { appSpace: 'Work', label: 'B', count: 1 } })}\n`);
    });
    let frame = '';
    socket.on('data', (chunk) => {
      frame += chunk.toString('utf8');
      const newline = frame.indexOf('\n');
      if (newline < 0) return;
      socket.end();
      try { resolve(notes.open(token, frame.slice(0, newline))); } catch (error) { reject(error); }
    });
    socket.on('error', reject);
  });
  assert.ok(refused.error, 'no handler, no mirror — it is refused, never silently dropped into nothing');
});

test('a listen failure closes every server already bound so a retry can bind again', async (context) => {
  const blocker = net.createServer();
  await new Promise((resolve, reject) => {
    blocker.once('error', reject);
    blocker.listen(0, '127.0.0.1', resolve);
  });
  let blockerClosed = false;
  const closeBlocker = () => new Promise((resolve) => {
    if (blockerClosed) return resolve();
    blockerClosed = true;
    blocker.close(() => resolve());
  });
  context.after(() => closeBlocker());
  const port = blocker.address().port;

  // 127.0.0.1 is taken while 127.0.0.2 is free: one listen fails after another has bound.
  const first = notes.createServer({ token, port, hosts: ['127.0.0.1', '127.0.0.2'], ...quiet });
  await assert.rejects(() => first.start());
  await first.close();
  await closeBlocker();

  const retry = notes.createServer({ token, port, hosts: ['127.0.0.1', '127.0.0.2'], ...quiet });
  context.after(() => retry.close());
  const address = await retry.start();
  assert.strictEqual(address.port, port, 'the retry binds the same port on both hosts');
});

test('the frame and the pairing code are exactly what Android speaks', () => {
  const frame = notes.seal(token, { action: 'read' });
  const parsed = JSON.parse(frame);
  assert.deepStrictEqual(Object.keys(parsed).sort(), ['data', 'nonce', 'tag'], 'one sealed frame: nonce, data, tag');
  assert.strictEqual(Buffer.from(parsed.nonce, 'base64').length, 12, 'a 12-byte nonce');

  // Sealed the way the documented Android client does it: key = sha256(token bytes), AAD "Bop LAN
  // notes v1", AES-256-GCM. If any of those change, this open() fails and the phone stops syncing.
  const sealLikeAndroid = (value) => {
    const nonce = crypto.randomBytes(12);
    const cipher = crypto.createCipheriv('aes-256-gcm',
      crypto.createHash('sha256').update(Buffer.from(token, 'hex')).digest(), nonce);
    cipher.setAAD(Buffer.from('Bop LAN notes v1'));
    const data = Buffer.concat([cipher.update(JSON.stringify(value)), cipher.final()]);
    return JSON.stringify({
      nonce: nonce.toString('base64'), data: data.toString('base64'), tag: cipher.getAuthTag().toString('base64'),
    });
  };
  assert.deepStrictEqual(notes.open(token, sealLikeAndroid({ action: 'read' })), { action: 'read' });

  const code = notes.makePairingCode(token, ['192.168.1.5']);
  assert.strictEqual(code.code, `BOPNOTES1:192.168.1.5:${notes.PORT}:${token}`);
  assert.deepStrictEqual(notes.parsePairingCode(code.code), { host: '192.168.1.5', port: notes.PORT, token });
});