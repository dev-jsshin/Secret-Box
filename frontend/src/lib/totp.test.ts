import { describe, expect, it } from 'vitest';
import { generateTotp, parseOtpAuthUri } from './totp';

// RFC 6238 부록 B (SHA-1, 8자리). secret은 "12345678901234567890"의 base32.
const SECRET = 'GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ';

describe('generateTotp', () => {
  it.each([
    [59, '94287082'],
    [1111111109, '07081804'],
    [1111111111, '14050471'],
    [1234567890, '89005924'],
    [2000000000, '69279037'],
    [20000000000, '65353130'],
  ])('RFC 6238 테스트 벡터 t=%i', async (timestamp, expected) => {
    expect(await generateTotp(SECRET, { timestamp, digits: 8 })).toBe(expected);
  });
});

describe('parseOtpAuthUri', () => {
  it('issuer와 계정을 나눠 읽는다', () => {
    expect(
      parseOtpAuthUri('otpauth://totp/GitHub:alice@example.com?secret=ABC&issuer=GitHub&period=30'),
    ).toMatchObject({ secret: 'ABC', issuer: 'GitHub', account: 'alice@example.com', period: 30 });
  });

  it('hotp와 secret이 없는 URI는 받지 않는다', () => {
    expect(parseOtpAuthUri('otpauth://hotp/a?secret=ABC')).toBeNull();
    expect(parseOtpAuthUri('otpauth://totp/a')).toBeNull();
  });
});
