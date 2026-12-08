import { HttpClient, httpResource } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { firstValueFrom } from 'rxjs';

export interface EmergencyRequest {
  id: number;
  medicamentId: number;
  pharmacienUserId: number;
  quantite: number;
  statut: 'OUVERTE' | 'SATISFAITE';
  dateCreation: string;
  commandeId: number | null;
  propositionRetenueId: number | null;
}

export interface EmergencyProposal {
  id: number;
  demandeUrgenteId: number;
  fournisseurUserId: number;
  quantiteProposee: number;
  prixUnitaire: number;
  statut: 'SOUMISE';
}

export interface AvailableOffer {
  offreId: number;
  fournisseurUserId: number;
  quantiteDisponible: number;
  prixUnitaire: number;
}

type RequestFields = Pick<EmergencyRequest, 'medicamentId' | 'quantite'>;
type ProposalFields = Pick<EmergencyProposal, 'quantiteProposee' | 'prixUnitaire'>;

const path = '/api/emergencies';

@Injectable({ providedIn: 'root' })
export class EmergencyApi {
  private readonly http = inject(HttpClient);

  requests = (pharmacy: () => number | undefined) => httpResource<EmergencyRequest[]>(() => {
    const id = pharmacy();
    return { url: path, params: id === undefined ? undefined : { pharmacienUserId: id } };
  });

  proposals = (request: () => number | undefined) => httpResource<EmergencyProposal[]>(() => {
    const id = request();
    return id === undefined ? undefined : path + '/' + id + '/proposals';
  });

  supplierProposals = (supplier: () => number | undefined) => httpResource<EmergencyProposal[]>(() => {
    const id = supplier();
    return id === undefined ? undefined : { url: path + '/proposals', params: { fournisseurUserId: id } };
  });

  offers = (request: () => number | undefined) => httpResource<AvailableOffer[]>(() => {
    const id = request();
    return id === undefined ? undefined : path + '/' + id + '/offers';
  });

  saveRequest(details: RequestFields, pharmacist: number, id?: number): Promise<EmergencyRequest> {
    return firstValueFrom(id === undefined
      ? this.http.post<EmergencyRequest>(path, { ...details, pharmacienUserId: pharmacist })
      : this.http.put<EmergencyRequest>(path + '/' + id, details));
  }

  acceptProposal(proposal: EmergencyProposal): Promise<EmergencyRequest> {
    return firstValueFrom(this.http.put<EmergencyRequest>(
      '/api/users/pharmacists/emergencies/' + proposal.demandeUrgenteId + '/proposals/' + proposal.id + '/accept',
      { quantiteProposee: proposal.quantiteProposee, prixUnitaire: proposal.prixUnitaire },
    ));
  }

  removeRequest(id: number): Promise<void> {
    return firstValueFrom(this.http.delete<void>(path + '/' + id));
  }

  sendProposal(id: number, supplier: number, details: ProposalFields): Promise<EmergencyProposal> {
    return firstValueFrom(this.http.post<EmergencyProposal>('/api/suppliers/emergencies/' + id + '/proposals',
      { ...details, fournisseurUserId: supplier }));
  }

  updateProposal(proposal: EmergencyProposal, details: ProposalFields): Promise<EmergencyProposal> {
    return firstValueFrom(this.http.put<EmergencyProposal>(
      path + '/' + proposal.demandeUrgenteId + '/proposals/' + proposal.id, details,
    ));
  }

  removeProposal(proposal: EmergencyProposal): Promise<void> {
    return firstValueFrom(this.http.delete<void>(path + '/' + proposal.demandeUrgenteId + '/proposals/' + proposal.id));
  }
}
