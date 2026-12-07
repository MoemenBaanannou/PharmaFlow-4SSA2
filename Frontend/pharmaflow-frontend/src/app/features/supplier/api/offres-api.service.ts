import { HttpClient, HttpHeaders, HttpParams, HttpResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { SUPPLIER_CONFIG } from '../supplier.config';
import { Disponibilite, Offre, OffreCreation, OffreModification, OffreVersionnee } from './offres.models';

/**
 * Appels aux endpoints REELS de Supplier (/api/offres...). Aucune route de reservation :
 * la reservation est la responsabilite d'Order Service (appel service a service).
 * Fourni par les routes Supplier (HttpClient y est declare), pas a la racine.
 */
@Injectable()
export class OffresApiService {
  private readonly http = inject(HttpClient);
  private readonly base = `${inject(SUPPLIER_CONFIG).apiBaseUrl}/api/offres`;

  lister(activesSeulement = false): Observable<Offre[]> {
    return this.http.get<Offre[]>(this.base, { params: new HttpParams().set('actives', activesSeulement) });
  }

  parFournisseur(fournisseurUserId: string): Observable<Offre[]> {
    return this.http.get<Offre[]>(`${this.base}/fournisseur/${encodeURIComponent(fournisseurUserId)}`);
  }

  parMedicament(medicamentIdExterne: number): Observable<Offre[]> {
    return this.http.get<Offre[]>(`${this.base}/medicament/${medicamentIdExterne}`);
  }

  consulter(id: string): Observable<OffreVersionnee> {
    return this.http.get<Offre>(`${this.base}/${encodeURIComponent(id)}`, { observe: 'response' }).pipe(map(versionnee));
  }

  disponibilite(id: string, quantite: number): Observable<Disponibilite> {
    return this.http.get<Disponibilite>(`${this.base}/${encodeURIComponent(id)}/disponibilite`, {
      params: new HttpParams().set('quantite', quantite),
    });
  }

  creer(offre: OffreCreation): Observable<OffreVersionnee> {
    return this.http.post<Offre>(this.base, offre, { observe: 'response' }).pipe(map(versionnee));
  }

  modifier(id: string, etag: string, modification: OffreModification): Observable<OffreVersionnee> {
    return this.http
      .put<Offre>(`${this.base}/${encodeURIComponent(id)}`, modification, { observe: 'response', headers: siMatch(etag) })
      .pipe(map(versionnee));
  }

  changerActivation(id: string, etag: string, activer: boolean): Observable<OffreVersionnee> {
    const action = activer ? 'activation' : 'desactivation';
    return this.http
      .patch<Offre>(`${this.base}/${encodeURIComponent(id)}/${action}`, null, { observe: 'response', headers: siMatch(etag) })
      .pipe(map(versionnee));
  }

  supprimer(id: string, etag: string): Observable<void> {
    return this.http
      .delete(`${this.base}/${encodeURIComponent(id)}`, { observe: 'response', headers: siMatch(etag) })
      .pipe(map(() => undefined));
  }
}

function siMatch(etag: string): HttpHeaders {
  return new HttpHeaders({ 'If-Match': etag });
}

function versionnee(reponse: HttpResponse<Offre>): OffreVersionnee {
  const etag = reponse.headers.get('ETag');
  if (!reponse.body || !etag) throw new Error('Reponse Supplier sans corps ou sans ETag.');
  return { offre: reponse.body, etag };
}
