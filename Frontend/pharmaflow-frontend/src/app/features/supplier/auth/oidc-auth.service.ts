import { Injectable, computed, inject, signal } from '@angular/core';
import { SUPPLIER_CONFIG } from '../supplier.config';
import { aleatoire, challengeS256, lireClaims } from './pkce';

interface Jetons {
  accessToken: string;
  refreshToken: string | null;
  idToken: string | null;
  expireA: number; // epoch ms
}

interface EtatConnexion {
  state: string;
  verifier: string;
  retour: string;
}

const CLE_ETAT = 'pharmaflow.supplier.oidc';

/**
 * Connexion Keycloak par Authorization Code + PKCE (client public, AUCUN secret).
 * Les jetons restent en memoire (signal), jamais dans localStorage : un rechargement de page
 * relance la connexion (rapide grace a la session SSO Keycloak). Seuls state/verifier, a usage
 * unique, passent par sessionStorage le temps de la redirection.
 */
@Injectable({ providedIn: 'root' })
export class OidcAuthService {
  private readonly config = inject(SUPPLIER_CONFIG);
  private readonly jetons = signal<Jetons | null>(null);
  private rafraichissement: Promise<boolean> | null = null;

  readonly claims = computed(() => {
    const j = this.jetons();
    return j ? lireClaims(j.accessToken) : null;
  });
  readonly connecte = computed(() => this.jetons() !== null);
  readonly roles = computed<string[]>(() => {
    const acces = this.claims()?.['realm_access'] as { roles?: unknown } | undefined;
    return Array.isArray(acces?.roles) ? (acces.roles as string[]) : [];
  });
  readonly nomUtilisateur = computed(() => (this.claims()?.['preferred_username'] as string | undefined) ?? '');
  readonly fournisseurId = computed(() => {
    const valeur = this.claims()?.[this.config.fournisseurIdClaim];
    return typeof valeur === 'string' && valeur.length > 0 ? valeur : null;
  });
  /** Roles PharmaFlow seulement (sans les roles techniques Keycloak), pour l'affichage. */
  readonly rolesMetier = computed(() => {
    const r = this.config.roles;
    return this.roles().filter((x) => [r.fournisseur, r.pharmacien, r.administrateur].includes(x));
  });
  readonly estFournisseur = computed(() => this.roles().includes(this.config.roles.fournisseur));
  readonly estPharmacien = computed(() => this.roles().includes(this.config.roles.pharmacien));
  readonly estAdministrateur = computed(() => this.roles().includes(this.config.roles.administrateur));

  private get base(): string {
    const k = this.config.keycloak;
    return `${k.url}/realms/${encodeURIComponent(k.realm)}/protocol/openid-connect`;
  }

  private get redirectUri(): string {
    return `${location.origin}/supplier/callback`;
  }

  async connecter(retour = '/supplier'): Promise<void> {
    const etat: EtatConnexion = { state: aleatoire(16), verifier: aleatoire(48), retour };
    sessionStorage.setItem(CLE_ETAT, JSON.stringify(etat));
    const params = new URLSearchParams({
      client_id: this.config.keycloak.clientId,
      response_type: 'code',
      scope: 'openid',
      redirect_uri: this.redirectUri,
      state: etat.state,
      code_challenge: await challengeS256(etat.verifier),
      code_challenge_method: 'S256',
    });
    location.assign(`${this.base}/auth?${params}`);
  }

  /** Traite le retour Keycloak ; renvoie l'URL interne ou aller ensuite. */
  async terminerConnexion(url: URL): Promise<string> {
    const brut = sessionStorage.getItem(CLE_ETAT);
    sessionStorage.removeItem(CLE_ETAT);
    const erreur = url.searchParams.get('error');
    if (erreur) throw new Error(`Keycloak a refuse la connexion (${erreur}).`);
    const code = url.searchParams.get('code');
    const etat = brut ? (JSON.parse(brut) as EtatConnexion) : null;
    if (!code || !etat || etat.state !== url.searchParams.get('state')) {
      throw new Error('Retour de connexion invalide ou expire. Recommencez la connexion.');
    }
    await this.demanderJetons({
      grant_type: 'authorization_code',
      code,
      redirect_uri: this.redirectUri,
      code_verifier: etat.verifier,
    });
    return etat.retour.startsWith('/') ? etat.retour : '/supplier';
  }

  /** Jeton d'acces valide (rafraichi s'il expire dans moins de 30 s), ou null. */
  async jetonAcces(): Promise<string | null> {
    const j = this.jetons();
    if (!j) return null;
    if (j.expireA - Date.now() > 30_000) return j.accessToken;
    if (!j.refreshToken) return null;
    this.rafraichissement ??= this.demanderJetons({ grant_type: 'refresh_token', refresh_token: j.refreshToken })
      .then(() => true)
      .catch(() => {
        this.jetons.set(null);
        return false;
      })
      .finally(() => (this.rafraichissement = null));
    return (await this.rafraichissement) ? this.jetons()?.accessToken ?? null : null;
  }

  /** Le backend a repondu 401 : la session locale n'est plus utilisable. */
  oublierSession(): void {
    this.jetons.set(null);
  }

  deconnecter(): void {
    const idToken = this.jetons()?.idToken;
    this.jetons.set(null);
    const params = new URLSearchParams({
      client_id: this.config.keycloak.clientId,
      post_logout_redirect_uri: `${location.origin}/supplier`,
    });
    // Avec id_token_hint, Keycloak deconnecte sans page de confirmation.
    if (idToken) params.set('id_token_hint', idToken);
    location.assign(`${this.base}/logout?${params}`);
  }

  private async demanderJetons(corps: Record<string, string>): Promise<void> {
    const reponse = await fetch(`${this.base}/token`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
      body: new URLSearchParams({ client_id: this.config.keycloak.clientId, ...corps }),
    });
    if (!reponse.ok) throw new Error(`Echec d'obtention du jeton Keycloak (HTTP ${reponse.status}).`);
    const json = (await reponse.json()) as { access_token: string; refresh_token?: string; id_token?: string; expires_in: number };
    this.jetons.set({
      accessToken: json.access_token,
      refreshToken: json.refresh_token ?? null,
      idToken: json.id_token ?? this.jetons()?.idToken ?? null,
      expireA: Date.now() + json.expires_in * 1000,
    });
  }
}
