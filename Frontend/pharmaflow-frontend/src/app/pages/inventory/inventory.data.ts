import { record, status, Workspace } from '../../shared/workspace';

export const workspace: Workspace = {
  icon: '▦',
  heading: 'Stocks et inventaire',
  description: 'Suivez les quantités disponibles, les lots et leurs dates de péremption.',
  focus: 'Lots à surveiller', focusDescription: 'Repérez les lots proches de leur seuil d’alerte.',
  listTitle: 'Lots en pharmacie', columns: ['Médicament', 'Pharmacie', 'Stock'], prefix: 'LOT',
  statuses: [status('Stock bas', 'Stocks bas', 'red'), status('Disponible', 'Lots disponibles', 'green'), status('À échéance', 'Lots à échéance', 'violet')],
  addLabel: 'Nouveau lot',
  rows: [
    record('LOT-405', 'Amoxicilline 500 mg', 'Pharmacie El Manar', '12 unités', 0, '01 déc.', 'Seuil d’alerte · 20 unités · Péremption 30 juin 2027'),
    record('LOT-404', 'Paracétamol 1 g', 'Pharmacie Centre Ville', '240 unités', 1, '01 déc.', 'Seuil d’alerte · 40 unités · Péremption 31 août 2027'),
    record('LOT-403', 'Insuline glargine', 'Pharmacie Les Jasmins', '8 unités', 0, '30 nov.', 'Seuil d’alerte · 15 unités · Péremption 31 mars 2027'),
    record('LOT-402', 'Ceftriaxone 1 g', 'Pharmacie Ariana', '44 unités', 2, '30 nov.', 'Péremption 31 déc. 2026'),
    record('LOT-401', 'Salbutamol 100 µg', 'Pharmacie du Lac', '95 unités', 1, '29 nov.', 'Péremption 31 juillet 2027'),
  ],
  related: { path: 'fournisseurs', label: 'Voir les offres fournisseurs' },
};
