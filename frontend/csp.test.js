import { describe, expect, it } from 'vitest';
import { origemDaApi, politicaCsp } from './csp.js';

describe('Content-Security-Policy do site', () => {
  it('libera só o próprio site e a origem da API', () => {
    const p = politicaCsp('https://tapetes-kalke-api.onrender.com/api/v1');
    expect(p).toContain("connect-src 'self' https://tapetes-kalke-api.onrender.com");
    expect(p).toContain("img-src 'self' data: blob: https://tapetes-kalke-api.onrender.com");
    expect(p).toContain("script-src 'self'");
    expect(p).not.toContain('unsafe-eval');
    expect(p).not.toContain('unsafe-inline');
    expect(p).toContain("object-src 'none'");
  });
  it('sem API configurada, fica só o próprio site', () => {
    expect(origemDaApi(undefined)).toBeNull();
    expect(politicaCsp(undefined)).toContain("connect-src 'self';");
  });
});
