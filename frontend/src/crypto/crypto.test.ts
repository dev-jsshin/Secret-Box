import { beforeAll, describe, expect, it } from 'vitest';
import { decrypt, decryptJson, encrypt, encryptJson } from './cipher';
import { deriveAuthHash, deriveKek, randomBytes, type KdfParams } from './kdf';
import { createAndProtectDek, unlockDek } from './keys';

// 실제 파라미터(64MB)는 느려서 테스트에서는 낮춘다.
const params: KdfParams = {
  salt: new Uint8Array(16).fill(1),
  iterations: 1,
  memoryKb: 1024,
  parallelism: 1,
};

describe('AES-GCM', () => {
  const key = randomBytes(32);

  it('암호화한 객체를 그대로 복원한다', async () => {
    const item = { name: '네이버', password: 'p@ss 워드' };
    const { ciphertext, iv } = await encryptJson(key, item);
    expect(await decryptJson(key, ciphertext, iv)).toEqual(item);
  });

  it('같은 내용도 매번 다른 IV와 암호문이 나온다', async () => {
    const data = new TextEncoder().encode('same');
    const a = await encrypt(key, data);
    const b = await encrypt(key, data);
    expect(a.iv).not.toEqual(b.iv);
    expect(a.ciphertext).not.toEqual(b.ciphertext);
  });

  it('암호문이 바뀌었거나 키가 다르면 복호화하지 않는다', async () => {
    const { ciphertext, iv } = await encrypt(key, new TextEncoder().encode('secret'));
    await expect(decrypt(randomBytes(32), ciphertext, iv)).rejects.toThrow();
    ciphertext[0] ^= 1;
    await expect(decrypt(key, ciphertext, iv)).rejects.toThrow();
  });
});

describe('마스터 비밀번호', () => {
  let kek: Uint8Array;

  beforeAll(async () => {
    kek = await deriveKek('master', params);
  });

  it('비밀번호나 salt가 다르면 다른 키가 나온다', async () => {
    expect(await deriveKek('master', params)).toEqual(kek);
    expect(await deriveKek('Master', params)).not.toEqual(kek);
    expect(await deriveKek('master', { ...params, salt: new Uint8Array(16) })).not.toEqual(kek);
  });

  it('서버로 보내는 authHash는 KEK와 다르다', async () => {
    const authHash = await deriveAuthHash(kek, 'master');
    expect(authHash).toHaveLength(32);
    expect(authHash).not.toEqual(kek);
  });

  it('맞는 비밀번호로만 DEK를 꺼낼 수 있다', async () => {
    const { dek, protectedDek, protectedDekIv } = await createAndProtectDek('master', params);
    expect(await unlockDek('master', params, protectedDek, protectedDekIv)).toEqual(dek);
    await expect(unlockDek('wrong', params, protectedDek, protectedDekIv)).rejects.toThrow();
  });
});
