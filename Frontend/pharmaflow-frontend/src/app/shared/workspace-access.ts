export type WorkspaceRole = 'pharmacist' | 'supplier' | 'logistics' | 'admin';
export type AccessMode = 'login' | 'register';
export type StaffRole = 'admin' | 'logistics';
export const isStaffRole = (role: WorkspaceRole): role is StaffRole => role === 'admin' || role === 'logistics';

export const workspaceAccess = {
  pharmacist: {
    role: 'pharmacist',
    label: 'Espace pharmacien',
    prefix: 'pharmacie',
    home: '/pharmacie',
    icon: '✚',
    heading: 'Gérez vos besoins urgents.',
    description: 'Déclarez un besoin en médicaments, comparez les propositions et suivez vos livraisons.',
  },
  supplier: {
    role: 'supplier',
    label: 'Espace fournisseur',
    prefix: 'espace-fournisseur',
    home: '/espace-fournisseur',
    icon: '◇',
    heading: 'Répondez aux besoins des pharmacies.',
    description: 'Gérez votre catalogue et suivez les propositions envoyées aux pharmacies.',
  },
  logistics: {
    role: 'logistics',
    label: 'Espace logistique',
    prefix: 'logistique',
    home: '/logistique',
    icon: '➜',
    heading: 'Coordonnez les livraisons.',
    description: 'Prenez en charge les commandes et suivez leur acheminement jusqu’à la pharmacie.',
  },
  admin: {
    role: 'admin',
    label: 'Back office',
    prefix: 'administration',
    home: '/administration',
    icon: '▦',
    heading: 'Pilotez les services PharmFlow.',
    description: 'Consultez les dossiers et gérez les comptes depuis les tableaux de bord.',
  },
} as const;

export const accessPath = (role: WorkspaceRole, mode: AccessMode): string =>
  `/${workspaceAccess[role].prefix}/${mode === 'login' ? 'connexion' : 'inscription'}`;

export const profilePath = (role: WorkspaceRole): string => `/${workspaceAccess[role].prefix}/profil`;
