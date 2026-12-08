import { record, status, Workspace } from '../../shared/workspace';

export const workspace: Workspace = {
  icon: '▤',
  heading: 'Commandes pharmacies',
  description: 'Suivez les commandes et leur confirmation jusqu’à la réception.',
  focus: 'Commandes à confirmer', focusDescription: 'Retrouvez les commandes qui attendent une confirmation.',
  listTitle: 'Suivi des commandes', columns: ['Commande', 'Pharmacie', 'Montant'], prefix: 'CMD',
  statuses: [status('En attente', 'Commandes en attente', 'red'), status('Confirmée', 'Commandes confirmées', 'violet'), status('Livrée', 'Commandes livrées', 'green')],
  addLabel: 'Nouvelle commande',
  rows: [
    record('CMD-305', 'Réapprovisionnement antibiotique', 'Pharmacie El Manar', '1 020,000 TND', 0, '01 déc.', 'Urgence liée · URG-106 · 120 unités d’amoxicilline'),
    record('CMD-304', 'Approvisionnement mensuel', 'Pharmacie Ariana', '630,000 TND', 1, '01 déc.'),
    record('CMD-303', 'Lot de paracétamol', 'Pharmacie Centre Ville', '850,000 TND', 2, '30 nov.', 'Urgence liée · URG-103 · 200 unités reçues'),
    record('CMD-302', 'Insuline et consommables', 'Pharmacie Les Jasmins', '747,000 TND', 0, '30 nov.'),
    record('CMD-301', 'Stock inhalateurs', 'Pharmacie du Lac', '792,000 TND', 2, '29 nov.'),
  ],
  related: { path: 'livraisons', label: 'Suivre les livraisons' },
};
