export const demoDrivers = [
  { id: 'amine', name: 'Amine Trabelsi', email: 'amine.livreur@pharmflow.example' },
  { id: 'sarra', name: 'Sarra Ben Salem', email: 'sarra.livreur@pharmflow.example' },
] as const;

export type DemoDriverId = typeof demoDrivers[number]['id'];

export const demoDriverById = (id: string | undefined) => demoDrivers.find(driver => driver.id === id);
