/** Miroir des DTO REELS de Supplier Service (tn.pharmaflow.supplier_service.dto). */

/** OffreProduitResponseDTO */
export interface Offre {
  id: string; // UUID
  medicamentIdExterne: number; // id Long de Pharmacy Inventory
  fournisseurUserId: string; // UUID User Service
  prixUnitaire: number;
  devise: string;
  quantiteDisponible: number;
  active: boolean;
}

/** OffreProduitRequestDTO (creation) */
export interface OffreCreation {
  medicamentIdExterne: number;
  prixUnitaire: number;
  devise: string;
  quantiteDisponible: number;
}

/** OffreProduitUpdateDTO (modification : le medicament ne change pas) */
export interface OffreModification {
  prixUnitaire: number;
  devise: string;
  quantiteDisponible: number;
}

/** DisponibiliteOffreResponseDTO */
export interface Disponibilite {
  offreId: string;
  active: boolean;
  quantiteDisponible: number;
  quantiteDemandee: number;
  disponible: boolean;
}

/** ApiErrorDTO renvoye par GlobalExceptionHandler */
export interface ErreurApi {
  timestamp?: string;
  status?: number;
  error?: string;
  message?: string;
  path?: string;
}

/** Une offre accompagnee de sa version HTTP (ETag) pour les ecritures avec If-Match. */
export interface OffreVersionnee {
  offre: Offre;
  etag: string;
}
