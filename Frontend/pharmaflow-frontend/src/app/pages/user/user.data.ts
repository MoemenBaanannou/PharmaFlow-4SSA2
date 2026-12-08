export const userRoles = {
  ADMIN: 'Administrateur',
  PHARMACIEN: 'Pharmacien',
  FOURNISSEUR: 'Fournisseur',
  LOGISTIQUE: 'Responsable logistique',
  LIVREUR: 'Livreur',
  ORGANISATEUR: 'Organisateur',
  PARTICIPANT: 'Participant',
} as const;

export const userStatuses = {
  INVITE: { label: 'Invité', tone: 'violet' },
  ACTIF: { label: 'Actif', tone: 'green' },
  INACTIF: { label: 'Inactif', tone: 'red' },
} as const;

export interface UserDetails {
  nom: string;
  email: string;
  role: keyof typeof userRoles;
  statut: keyof typeof userStatuses;
}

export interface UserForm extends UserDetails {
  password?: string;
  pharmacieId?: string;
}

export interface User extends UserDetails {
  id: number;
  pharmacieId?: string | null;
}
