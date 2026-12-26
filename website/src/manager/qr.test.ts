import { createHash } from 'node:crypto';
import { expect, test } from 'vitest';
import { appAddress, newAppKey } from './api';
import { longest, qrCode } from './qr';

/** A code that a real scanner (zbarimg) read correctly. If this changes, scan the new one before saving its hash here. */
test('the QR code is still the one that was scanned', () => {
  const rows = qrCode('otpauth://totp/Kobyte:Steve?secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ&issuer=Kobyte').map((row) => row.map(Number).join(''));
  expect(createHash('sha256').update(rows.join('')).digest('hex')).toBe('2d6f1ee1aa1fb2b889940661f04b187f6d1856153736cd17ec8e257dfd2d51c4');
});

test('the longest name fits, and longer texts are refused', () => {
  const address = appAddress('x'.repeat(20), newAppKey());
  expect(address).toMatch(/secret=[A-Z2-7]{32}&/);
  expect(qrCode(address)).toHaveLength(37);
  expect(() => qrCode('x'.repeat(longest + 1))).toThrow(RangeError);
});
