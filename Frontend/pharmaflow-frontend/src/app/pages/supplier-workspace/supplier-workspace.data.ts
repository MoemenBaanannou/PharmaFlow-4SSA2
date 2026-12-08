export const supplierViews = [
  { key: 'requests', label: 'Demandes urgentes', icon: '✦' },
  { key: 'catalog', label: 'Mon catalogue', icon: '◇' },
  { key: 'proposals', label: 'Mes propositions', icon: '▤' },
  { key: 'reservations', label: 'Réservations', icon: '▦' },
  { key: 'orders', label: 'Commandes à préparer', icon: '➜' },
] as const;

export type SupplierView = typeof supplierViews[number]['key'];
