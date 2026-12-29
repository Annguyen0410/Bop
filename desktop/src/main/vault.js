'use strict';

/**
 * The email password vault ("két mật khẩu"), the desktop twin of the Android vault in Bop 2.5.0.
 *
 * Each password is sealed on its own before it touches the disk, with the same platform secret
 * store that protects Bop's settings (Windows DPAPI through `safeStorage`): the sealed blob only
 * opens for the same Windows account on the same machine. The file that holds the vault is
 * therefore useless anywhere else — and that is also the trade-off, stated plainly: there is no
 * master key and no recovery, by design. A change of machine or Windows account means re-entering
 * the passwords, never a back door.
 *
 * The list the dashboard draws carries no password at all — sealed or not. Plaintext exists only
 * in the answer to an explicit reveal.
 */

const fs = require('fs');
const path = require('path');
const crypto = require('crypto');

const VAULT_VERSION = 1;

class Vault {
  /**
   * @param {{file: string, seal: (text: string) => Promise<string>|string,
   *   open: (sealed: string) => Promise<string|{password: string, sealed: string}>|string|{password: string, sealed: string},
   *   now?: () => number}} deps
   *   `seal`/`open` come from the caller so the whole store is unit-testable with a fake cipher.
   *   `seal` returns the sealed ciphertext as a string (base64 in the app); `open` returns the plain
   *   password, or `{ password, sealed }` when the OS key store rotated its key and the caller
   *   re-encrypted the password — the rotated ciphertext is then written back to the vault file.
   */
  constructor({ file, seal, open, now } = {}) {
    if (!file || !seal || !open) throw new Error('Vault needs a file, a seal and an open.');
    this.file = file;
    this.seal = seal;
    this.open = open;
    this.now = now || (() => Date.now());
    this.entries = null;
  }

  async load() {
    if (this.entries) return this.entries;
    try {
      const raw = JSON.parse(fs.readFileSync(this.file, 'utf8'));
      const list = Array.isArray(raw && raw.entries) ? raw.entries : [];
      this.entries = list
        .filter((entry) => entry && typeof entry.email === 'string' && entry.email && typeof entry.sealedPassword === 'string')
        .map((entry) => ({
          id: String(entry.id || crypto.randomUUID()),
          email: String(entry.email),
          sealedPassword: String(entry.sealedPassword),
          label: String(entry.label || ''),
          updatedAt: Number(entry.updatedAt) || 0,
        }));
    } catch (_) {
      // Missing or unreadable file is an empty vault, not a failure to sign in to the hub.
      this.entries = [];
    }
    return this.entries;
  }

  async save() {
    const payload = JSON.stringify({
      version: VAULT_VERSION,
      entries: this.entries.map((entry) => ({
        id: entry.id,
        email: entry.email,
        // The only place a password exists on disk: sealed, one blob per entry.
        sealedPassword: entry.sealedPassword,
        label: entry.label,
        updatedAt: entry.updatedAt,
      })),
    }, null, 2);
    fs.mkdirSync(path.dirname(this.file), { recursive: true });
    fs.writeFileSync(this.file, payload, 'utf8');
  }

  /** The dashboard's view: identity and notes, never a password in any form. */
  async list() {
    const entries = await this.load();
    return entries
      .map(({ id, email, label, updatedAt }) => ({ id, email, label, updatedAt }))
      .sort((a, b) => a.email.localeCompare(b.email));
  }

  async add({ email, password, label } = {}) {
    const normalized = String(email || '').trim().toLowerCase();
    const secret = String(password || '');
    if (!normalized || !secret) return { error: 'An email and a password are required.' };
    const entries = await this.load();
    const existing = entries.find((entry) => entry.email === normalized);
    const entry = {
      id: existing ? existing.id : crypto.randomUUID(),
      email: normalized,
      sealedPassword: await this.seal(secret),
      label: String(label || '').trim(),
      updatedAt: this.now(),
    };
    this.entries = entries.filter((item) => item.id !== entry.id).concat(entry);
    await this.save();
    return { entry: (({ id, email: mail, label: note, updatedAt }) => ({ id, email: mail, label: note, updatedAt }))(entry) };
  }

  async reveal(id) {
    const entries = await this.load();
    const entry = entries.find((item) => item.id === id);
    if (!entry) return { error: 'No such account.' };
    const opened = await this.open(entry.sealedPassword);
    if (opened && typeof opened === 'object') {
      // The key store rotated its key underneath the file: keep the re-encrypted ciphertext so the next
      // reveal (and the next launch) uses the new key instead of the stale one.
      if (typeof opened.password !== 'string') return { error: 'No such account.' };
      if (typeof opened.sealed === 'string' && opened.sealed) {
        entry.sealedPassword = opened.sealed;
        await this.save();
      }
      return { password: opened.password };
    }
    return { password: opened };
  }

  async remove(id) {
    const entries = await this.load();
    const before = entries.length;
    this.entries = entries.filter((item) => item.id !== id);
    if (this.entries.length === before) return { error: 'No such account.' };
    await this.save();
    return { ok: true };
  }
}

module.exports = { Vault, VAULT_VERSION };