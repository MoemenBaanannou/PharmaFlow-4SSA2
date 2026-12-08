import { record, status, Workspace } from '../../shared/workspace';

export const workspace: Workspace = {
  icon: '♢',
  heading: 'Centre de notifications',
  description: 'Consultez les alertes émises par les services PharmFlow.',
  focus: 'Alertes non lues', focusDescription: 'Retrouvez les informations en attente de lecture.',
  listTitle: 'Historique des alertes', columns: ['Notification', 'Service', 'Référence'], prefix: 'NOT',
  recordAction: { label: 'Marquer comme lue', fromStatus: 0, toStatus: 1 },
  statuses: [status('Non lue', 'Alertes non lues', 'red'), status('Lue', 'Alertes lues', 'green'), status('Archivée', 'Alertes archivées', 'violet')],
  rows: [
    record('NOT-905', 'Nouvelle urgence ouverte', 'Urgences', 'URG-106', 0, '01 déc.', 'Amoxicilline 500 mg · 120 unités demandées par Pharmacie El Manar'),
    record('NOT-904', 'Nouvelle urgence ouverte', 'Urgences', 'URG-105', 0, '01 déc.', 'Insuline glargine · 30 unités demandées par Pharmacie Les Jasmins'),
    record('NOT-903', 'Alerte de stock bas', 'Stocks', 'LOT-403', 1, '30 nov.', 'Exemple d’alerte de stock'),
    record('NOT-902', 'Confirmation de réception', 'Livraisons', 'LIV-504', 1, '30 nov.'),
    record('NOT-901', 'Rappel de campagne', 'Campagnes', 'CAM-602', 2, '25 nov.'),
  ],
  related: { path: '', label: 'Consulter les urgences' },
};
