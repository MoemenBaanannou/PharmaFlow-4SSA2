export const demoPharmacies = [
  { id: 'el-manar', name: 'Pharmacie El Manar', address: 'Avenue du Campus, El Manar, Tunis' },
  { id: 'ariana', name: 'Pharmacie Ariana', address: 'Avenue de l’Indépendance, Ariana' },
  { id: 'les-jasmins', name: 'Pharmacie Les Jasmins', address: 'Rue des Jasmins, La Marsa' },
] as const;

export type DemoPharmacyId = typeof demoPharmacies[number]['id'];
export const defaultPharmacyId: DemoPharmacyId = 'el-manar';

export const demoPharmacyById = (id: string) => demoPharmacies.find(pharmacy => pharmacy.id === id);

export const demoPharmacyName = (id: DemoPharmacyId): string =>
  demoPharmacyById(id)?.name ?? demoPharmacies[0].name;
