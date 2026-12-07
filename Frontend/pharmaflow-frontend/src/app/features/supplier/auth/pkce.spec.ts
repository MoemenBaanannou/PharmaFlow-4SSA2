import { aleatoire, base64Url, challengeS256, lireClaims } from './pkce';

describe('PKCE', () => {
  it('calcule le challenge S256 de l exemple de la RFC 7636', async () => {
    expect(await challengeS256('dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk')).toBe('E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM');
  });

  it('produit un verifier aleatoire en base64url sans remplissage', () => {
    const a = aleatoire(48);
    expect(a).toMatch(/^[A-Za-z0-9_-]{64}$/);
    expect(aleatoire(48)).not.toBe(a);
  });

  it('encode en base64url', () => {
    expect(base64Url(new Uint8Array([251, 255]))).toBe('-_8');
  });

  it('lit les claims d un JWT (affichage seulement)', () => {
    const payload = base64Url(new TextEncoder().encode(JSON.stringify({ preferred_username: 'fournisseur1', fournisseur_id: 'abc' })));
    expect(lireClaims(`e30.${payload}.sig`)).toEqual({ preferred_username: 'fournisseur1', fournisseur_id: 'abc' });
    expect(lireClaims('pas-un-jwt')).toBeNull();
  });
});
