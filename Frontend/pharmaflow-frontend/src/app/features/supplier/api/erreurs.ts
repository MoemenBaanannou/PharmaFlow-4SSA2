import { HttpErrorResponse } from '@angular/common/http';
import { ErreurApi } from './offres.models';

export interface ErreurAffichee {
  statut: number;
  titre: string;
  detail: string;
  /** La donnee a change cote serveur : il faut recharger avant de recommencer. */
  rechargerConseille: boolean;
}

const TITRES: Record<number, string> = {
  0: 'Service Supplier injoignable',
  400: 'Donnees refusees',
  401: 'Session expiree',
  403: 'Action non autorisee',
  404: 'Introuvable',
  409: 'Conflit',
  412: 'Offre modifiee entre-temps',
  428: 'Version manquante',
  502: 'Reponse invalide d un service distant',
  503: 'Service temporairement indisponible',
};

const DETAILS: Record<number, string> = {
  0: 'Verifiez que Supplier est demarre (ou la Gateway) puis reessayez.',
  401: 'Votre session n est plus valide. Reconnectez-vous.',
  403: 'Votre role ou la propriete de l offre ne permet pas cette action.',
  412: 'Quelqu un a modifie cette offre depuis son chargement. Rechargez-la, verifiez les valeurs, puis recommencez.',
  502: 'Pharmacy Inventory a renvoye une reponse inattendue. Aucune donnee n a ete enregistree.',
  503: 'Pharmacy Inventory ou un composant requis ne repond pas. Aucune donnee n a ete enregistree ; reessayez plus tard.',
};

/** Traduit une erreur HTTP de Supplier en message clair, sans inventer de succes. */
export function traduireErreur(erreur: unknown): ErreurAffichee {
  if (!(erreur instanceof HttpErrorResponse)) {
    return { statut: -1, titre: 'Erreur inattendue', detail: String((erreur as Error)?.message ?? erreur), rechargerConseille: false };
  }
  const statut = erreur.status;
  const corps = (typeof erreur.error === 'object' && erreur.error !== null ? erreur.error : {}) as ErreurApi;
  const messageServeur = typeof corps.message === 'string' && corps.message.trim() ? corps.message : null;
  const titre = TITRES[statut] ?? (statut >= 500 ? 'Erreur du service Supplier' : `Erreur HTTP ${statut}`);
  const detail = messageServeur ?? DETAILS[statut] ?? 'La requete n a pas abouti.';
  return { statut, titre, detail, rechargerConseille: statut === 409 || statut === 412 };
}
