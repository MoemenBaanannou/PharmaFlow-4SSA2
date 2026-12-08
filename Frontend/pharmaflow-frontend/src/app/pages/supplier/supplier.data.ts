import { record, status, Workspace } from '../../shared/workspace';

export const workspace: Workspace = {
  icon: '◇',
  heading: 'Offres fournisseurs',
  description: 'Consultez les offres, les prix unitaires et la disponibilité des médicaments.',
  focus: 'Offres disponibles', focusDescription: 'Comparez les offres qui peuvent être proposées aux pharmacies.',
  listTitle: 'Catalogue des offres', columns: ['Médicament', 'Fournisseur', 'Disponibilité'], prefix: 'OFF',
  statuses: [status('Disponible', 'Offres disponibles', 'green'), status('Réservée', 'Offres réservées', 'violet'), status('Épuisée', 'Offres épuisées', 'red')],
  addLabel: 'Nouvelle offre',
  rows: [
    record('OFF-205', 'Amoxicilline 500 mg', 'Médi Distribution', '120 unités', 0, '01 déc.', 'Prix unitaire · 8,500 TND'),
    record('OFF-204', 'Insuline glargine', 'Pharma Nord', '35 unités', 0, '01 déc.', 'Prix unitaire · 24,900 TND'),
    record('OFF-203', 'Salbutamol 100 µg', 'Santé Logistique', '60 unités', 1, '30 nov.', 'Prix unitaire · 13,200 TND'),
    record('OFF-202', 'Paracétamol 1 g', 'Médi Distribution', '200 unités', 0, '30 nov.', 'Prix unitaire · 4,250 TND'),
    record('OFF-201', 'Ceftriaxone 1 g', 'Pharma Nord', '0 unité', 2, '29 nov.', 'Dernier prix unitaire · 10,500 TND'),
  ],
  related: { path: '', label: 'Consulter les urgences' },
};
