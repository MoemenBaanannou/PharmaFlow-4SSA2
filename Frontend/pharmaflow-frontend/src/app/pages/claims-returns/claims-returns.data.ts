import { record, status, Workspace } from '../../shared/workspace';

export const workspace: Workspace = {
  icon: '⚑',
  heading: 'Réclamations et retours',
  description: 'Suivez les incidents, les décisions et les demandes de retour fournisseur.',
  focus: 'Réclamations à examiner', focusDescription: 'Identifiez les dossiers qui demandent une décision.',
  listTitle: 'Dossiers de réclamation', columns: ['Motif', 'Pharmacie', 'Commande'], prefix: 'REC',
  statuses: [status('À examiner', 'Dossiers à examiner', 'red'), status('Retour validé', 'Retours validés', 'violet'), status('Clôturée', 'Dossiers clôturés', 'green')],
  addLabel: 'Nouvelle réclamation',
  rows: [
    record('REC-705', 'Colis endommagé', 'Pharmacie Ennasr', 'CMD-299', 0, '01 déc.', 'Deux boîtes signalées endommagées à la réception'),
    record('REC-704', 'Quantité incorrecte', 'Pharmacie du Lac', 'CMD-295', 0, '30 nov.'),
    record('REC-703', 'Lot proche de la péremption', 'Pharmacie Ariana', 'CMD-294', 1, '30 nov.', 'Retour accepté par le fournisseur'),
    record('REC-702', 'Erreur de référence', 'Pharmacie El Manar', 'CMD-288', 2, '28 nov.'),
    record('REC-701', 'Manquant à la livraison', 'Pharmacie Les Jasmins', 'CMD-286', 2, '27 nov.'),
  ],
  related: { path: 'livraisons', label: 'Consulter les livraisons' },
};
