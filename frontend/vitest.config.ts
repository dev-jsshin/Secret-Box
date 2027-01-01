import { defineConfig } from 'vitest/config';

// vite.config.ts의 mkcert 플러그인은 로컬 인증서를 설치하므로 테스트에서는 쓰지 않는다.
export default defineConfig({
  test: { environment: 'node' },
});
