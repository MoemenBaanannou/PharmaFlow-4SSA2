import { HttpErrorResponse, provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { traduireErreur } from './erreurs';
import { OffresApiService } from './offres-api.service';
import { Offre } from './offres.models';

// Tests unitaires du client HTTP (serveur simule par HttpTestingController).
// L'integration reelle avec Supplier et Keycloak est verifiee a part, dans le navigateur.
const OFFRE: Offre = {
  id: '11111111-1111-1111-1111-111111111111', medicamentIdExterne: 1, fournisseurUserId: '22222222-2222-2222-2222-222222222222',
  prixUnitaire: 12.5, devise: 'TND', quantiteDisponible: 100, active: true,
};

describe('OffresApiService', () => {
  let api: OffresApiService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting(), OffresApiService] });
    api = TestBed.inject(OffresApiService);
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());

  it('lit l ETag lors de la consultation', async () => {
    const resultat = firstValueFrom(api.consulter(OFFRE.id));
    http.expectOne(`/api/offres/${OFFRE.id}`).flush(OFFRE, { headers: { ETag: '"3"' } });
    expect(await resultat).toEqual({ offre: OFFRE, etag: '"3"' });
  });

  it('envoie If-Match et le DTO de modification sans medicament', async () => {
    const resultat = firstValueFrom(api.modifier(OFFRE.id, '"3"', { prixUnitaire: 11.9, devise: 'TND', quantiteDisponible: 90 }));
    const req = http.expectOne(`/api/offres/${OFFRE.id}`);
    expect(req.request.method).toBe('PUT');
    expect(req.request.headers.get('If-Match')).toBe('"3"');
    expect(req.request.body).toEqual({ prixUnitaire: 11.9, devise: 'TND', quantiteDisponible: 90 });
    req.flush({ ...OFFRE, prixUnitaire: 11.9 }, { headers: { ETag: '"4"' } });
    expect((await resultat).etag).toBe('"4"');
  });

  it('active et desactive avec If-Match sur les routes PATCH reelles', () => {
    api.changerActivation(OFFRE.id, '"4"', false).subscribe();
    const req = http.expectOne(`/api/offres/${OFFRE.id}/desactivation`);
    expect(req.request.method).toBe('PATCH');
    expect(req.request.headers.get('If-Match')).toBe('"4"');
    req.flush({ ...OFFRE, active: false }, { headers: { ETag: '"5"' } });
  });

  it('supprime avec If-Match', () => {
    api.supprimer(OFFRE.id, '"5"').subscribe();
    const req = http.expectOne(`/api/offres/${OFFRE.id}`);
    expect(req.request.method).toBe('DELETE');
    expect(req.request.headers.get('If-Match')).toBe('"5"');
    req.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('demande la disponibilite pour une quantite', () => {
    api.disponibilite(OFFRE.id, 7).subscribe();
    http.expectOne(`/api/offres/${OFFRE.id}/disponibilite?quantite=7`).flush({});
  });

  it('rejette une reponse sans ETag au lieu d inventer une version', async () => {
    const resultat = firstValueFrom(api.consulter(OFFRE.id));
    http.expectOne(`/api/offres/${OFFRE.id}`).flush(OFFRE);
    await expect(resultat).rejects.toThrow(/ETag/);
  });

  it('un 412 conseille de recharger', async () => {
    const resultat = firstValueFrom(api.modifier(OFFRE.id, '"1"', { prixUnitaire: 1, devise: 'TND', quantiteDisponible: 1 }));
    http.expectOne(`/api/offres/${OFFRE.id}`).flush(
      { status: 412, message: 'La version fournie est obsolete.' }, { status: 412, statusText: 'Precondition Failed' });
    const erreur = traduireErreur(await resultat.catch((e: unknown) => e));
    expect(erreur.statut).toBe(412);
    expect(erreur.rechargerConseille).toBe(true);
    expect(erreur.detail).toBe('La version fournie est obsolete.');
  });
});

describe('traduireErreur', () => {
  const erreur = (status: number, error: unknown = null) => new HttpErrorResponse({ status, error });

  it.each([
    [401, 'Session expiree'], [403, 'Action non autorisee'], [404, 'Introuvable'], [409, 'Conflit'],
    [502, 'Reponse invalide d un service distant'], [503, 'Service temporairement indisponible'], [0, 'Service Supplier injoignable'],
  ])('HTTP %i -> %s', (statut, titre) => {
    expect(traduireErreur(erreur(statut)).titre).toBe(titre);
  });

  it('prefere le message metier du serveur', () => {
    expect(traduireErreur(erreur(404, { message: 'Le medicament demande est absent du referentiel Inventory.' })).detail)
      .toBe('Le medicament demande est absent du referentiel Inventory.');
  });

  it('donne un message clair pour un 503 sans corps', () => {
    expect(traduireErreur(erreur(503)).detail).toContain('Aucune donnee n a ete enregistree');
  });
});
