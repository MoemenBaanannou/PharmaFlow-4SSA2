/** Outils PKCE (RFC 7636) et lecture des claims d'un JWT, sans dependance externe. */

export function base64Url(octets: Uint8Array): string {
  let binaire = '';
  octets.forEach((o) => (binaire += String.fromCharCode(o)));
  return btoa(binaire).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

export function aleatoire(taille = 32): string {
  const octets = new Uint8Array(taille);
  crypto.getRandomValues(octets);
  return base64Url(octets);
}

export async function challengeS256(verifier: string): Promise<string> {
  const empreinte = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(verifier));
  return base64Url(new Uint8Array(empreinte));
}

/**
 * Lit le contenu d'un JWT pour l'AFFICHAGE seulement (nom, roles, fournisseur_id).
 * La signature n'est pas verifiee ici : c'est le backend qui valide le token a chaque appel.
 */
export function lireClaims(jwt: string): Record<string, unknown> | null {
  const morceaux = jwt.split('.');
  if (morceaux.length !== 3) return null;
  try {
    let segment = morceaux[1].replace(/-/g, '+').replace(/_/g, '/');
    segment += '='.repeat((4 - (segment.length % 4)) % 4);
    const octets = Uint8Array.from(atob(segment), (c) => c.charCodeAt(0));
    return JSON.parse(new TextDecoder().decode(octets)) as Record<string, unknown>;
  } catch {
    return null;
  }
}
