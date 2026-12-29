'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { Vault } = require('../src/main/vault.js');

// A stand-in for the platform secret store: a real transform (so plaintext is provably absent
// from the file) that the tests can invert. On Windows the caller passes safeStorage instead.
const fakeCipher = {
  seal: (text) => Buffer.from(String(text), 'utf8').toString('base64'),
  open: (sealed) => Buffer.from(String(sealed), 'base64').toString('utf8'),
};

function tempVault(t) {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'bop-vault-'));
  t.after(() => fs.rmSync(dir, { recursive: true, force: true }));
  return new Vault({ file: path.join(dir, 'vault.json'), ...fakeCipher, now: () => 1000 });
}

test('the vault file never contains the raw password and reveals only on request', async (t) => {
  const vault = tempVault(t);
  const saved = await vault.add({ email: 'An@Example.com', password: 'mat-khau-bi-mat', label: 'chinh' });

  const onDisk = fs.readFileSync(vault.file, 'utf8');
  assert.ok(onDisk.includes('an@example.com')); // the email is the lookup key…
  assert.ok(!onDisk.includes('mat-khau-bi-mat')); // …but the password exists only sealed

  // The list carries no password at all, in any form.
  const listed = await vault.list();
  assert.equal(listed.length, 1);
  assert.deepEqual(Object.keys(listed[0]).sort(), ['email', 'id', 'label', 'updatedAt']);
  assert.equal(listed[0].email, 'an@example.com'); // normalised

  assert.deepEqual(await vault.reveal(listed[0].id), { password: 'mat-khau-bi-mat' });
  assert.ok(saved.entry.id === listed[0].id);
});

test('adding the same email again replaces the password, keeping one row', async (t) => {
  const vault = tempVault(t);
  await vault.add({ email: 'a@example.com', password: 'first' });
  await vault.add({ email: 'A@example.com', password: 'second', label: 'updated' });
  const listed = await vault.list();
  assert.equal(listed.length, 1);
  assert.equal(listed[0].label, 'updated');
  assert.deepEqual(await vault.reveal(listed[0].id), { password: 'second' });
});

test('reveal of an unknown account is an error, and remove forgets the row', async (t) => {
  const vault = tempVault(t);
  const added = await vault.add({ email: 'a@example.com', password: 'x' });
  assert.ok((await vault.reveal('no-such')).error);
  assert.deepEqual(await vault.remove(added.entry.id), { ok: true });
  assert.deepEqual(await vault.list(), []);
  assert.ok((await vault.remove(added.entry.id)).error);
});

test('a missing or broken file is an empty vault, not a failure to open the hub', async (t) => {
  const vault = tempVault(t);
  fs.writeFileSync(vault.file, '{not json', 'utf8');
  assert.deepEqual(await vault.list(), []);
  // …and saving after that writes a clean file again.
  await vault.add({ email: 'b@example.com', password: 'y' });
  assert.equal((await vault.list()).length, 1);
});

test('entries need both an email and a password', async (t) => {
  const vault = tempVault(t);
  assert.ok((await vault.add({ email: '', password: 'x' })).error);
  assert.ok((await vault.add({ email: 'a@example.com', password: '' })).error);
  assert.deepEqual(await vault.list(), []);
});

test('a rotated key store re-encrypts the password and writes the new ciphertext back', async (t) => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'bop-vault-'));
  t.after(() => fs.rmSync(dir, { recursive: true, force: true }));
  const file = path.join(dir, 'vault.json');
  const sealV1 = (text) => Buffer.from(`v1:${text}`, 'utf8').toString('base64');
  const sealV2 = (text) => Buffer.from(`v2:${text}`, 'utf8').toString('base64');
  const first = new Vault({ file, seal: sealV1, open: (sealed) => Buffer.from(String(sealed), 'base64').toString('utf8').slice(3) });
  const saved = await first.add({ email: 'a@example.com', password: 'rotated-secret' });

  const second = new Vault({
    file,
    seal: sealV2,
    open: async (sealed) => {
      const decoded = Buffer.from(String(sealed), 'base64').toString('utf8');
      if (decoded.startsWith('v1:')) return { password: decoded.slice(3), sealed: sealV2(decoded.slice(3)) };
      return decoded.slice(3);
    },
  });
  assert.deepEqual(await second.reveal(saved.entry.id), { password: 'rotated-secret' });
  const stored = JSON.parse(fs.readFileSync(file, 'utf8')).entries[0].sealedPassword;
  assert.strictEqual(Buffer.from(stored, 'base64').toString('utf8'), 'v2:rotated-secret',
    'the rotated ciphertext is persisted so the next launch uses the new key');
});