import { record, status, Workspace } from '../../shared/workspace';

export const workspace: Workspace = {
  icon: '➜',
  heading: 'Livraisons et réceptions',
  description: 'Suivez les expéditions, les livreurs et les réceptions par pharmacie.',
  focus: 'Livraisons en cours', focusDescription: 'Consultez les colis en route et leur destination.',
  listTitle: 'Suivi des livraisons', columns: ['Destination', 'Livreur', 'Commande'], prefix: 'LIV',
  statuses: [status('En cours', 'Livraisons en cours', 'violet'), status('Réceptionnée', 'Livraisons reçues', 'green'), status('Incident', 'Incidents de livraison', 'red')],
  addLabel: 'Nouvelle livraison',
  rows: [
    record('LIV-505', 'Pharmacie Ariana', 'Transport Médical Tunis', 'CMD-304', 0, '01 déc.', 'Réception prévue · 02 déc.'),
    record('LIV-504', 'Pharmacie Centre Ville', 'Santé Express', 'CMD-303', 1, '30 nov.', 'Réception confirmée · 17:12'),
    record('LIV-503', 'Pharmacie du Lac', 'Santé Express', 'CMD-301', 1, '30 nov.'),
    record('LIV-502', 'Pharmacie Ennasr', 'Transport Médical Tunis', 'CMD-299', 2, '29 nov.', 'Colis endommagé signalé à la réception'),
    record('LIV-501', 'Pharmacie Les Jasmins', 'LogiPharma', 'CMD-298', 1, '29 nov.'),
  ],
  related: { path: 'commandes', label: 'Consulter les commandes' },
};
