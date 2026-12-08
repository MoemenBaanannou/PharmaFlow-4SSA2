export const pharmacyViews = {
  overview: {
    label: 'Vue d’ensemble',
    icon: '⌂',
    title: 'Votre espace pharmacien',
    description: 'Déclarez un besoin urgent, comparez les offres fournisseurs et suivez votre livraison.',
    list: 'Mes demandes',
    guide: 'Ouvrez une demande pour consulter ses offres ou sa livraison.',
    empty: 'Aucune demande dans ce statut.',
  },
  stock: {
    label: 'Stocks',
    icon: '▦',
    title: 'Référentiel médicaments',
    description: 'Consultez le référentiel et gérez les quantités et les dates de péremption de vos lots.',
    list: 'Médicaments du référentiel',
    guide: 'Sélectionnez un médicament pour consulter ses lots.',
    empty: 'Aucun médicament ne correspond à votre recherche.',
  },
  emergencies: {
    label: 'Urgences',
    icon: '✦',
    title: 'Mes demandes urgentes',
    description: 'Déclarez un besoin en médicaments et consultez le statut de vos demandes.',
    list: 'Historique des demandes',
    guide: 'Sélectionnez une demande pour consulter sa quantité et son statut.',
    empty: 'Aucune demande dans ce statut.',
  },
  suppliers: {
    label: 'Propositions reçues',
    icon: '◇',
    title: 'Propositions reçues',
    description: 'Comparez les prix unitaires, les quantités proposées et les délais de livraison.',
    list: 'Demandes sans commande',
    guide: 'Sélectionnez une demande pour ouvrir ses offres fournisseurs.',
    empty: 'Toutes vos demandes ont déjà une commande associée.',
  },
  orders: {
    label: 'Commandes',
    icon: '▤',
    title: 'Mes commandes',
    description: 'Retrouvez la confirmation et la référence de chaque commande.',
    list: 'Historique des commandes',
    guide: 'Sélectionnez une commande pour consulter l’offre choisie.',
    empty: 'Créez une commande à partir des offres disponibles.',
  },
  deliveries: {
    label: 'Livraisons',
    icon: '➜',
    title: 'Suivi des livraisons',
    description: 'Suivez vos livraisons et confirmez la réception des médicaments.',
    list: 'Mes livraisons',
    guide: 'Sélectionnez une livraison pour ouvrir ses étapes de suivi.',
    empty: 'Aucune livraison dans ce statut.',
  },
  claims: {
    label: 'Réclamations',
    icon: '⚑',
    title: 'Réclamations et retours',
    description: 'Retrouvez les problèmes signalés après réception et suivez leur traitement.',
    list: 'Mes réclamations',
    guide: 'Sélectionnez un dossier pour suivre son traitement.',
    empty: 'Aucune réclamation envoyée.',
  },
} as const;

export type PharmacyView = keyof typeof pharmacyViews;

export const pharmacyNavigation = Object.entries(pharmacyViews) as [PharmacyView, typeof pharmacyViews[PharmacyView]][];
