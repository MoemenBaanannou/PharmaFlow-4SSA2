import { DemoPharmacyId } from '../../../shared/demo-pharmacies';

export interface StockLot {
  code: string;
  quantity: number;
  expiresInDays: number;
}

export interface StockItem {
  medicine: string;
  threshold: number;
  lots: StockLot[];
}

export const demoStock: Record<DemoPharmacyId, StockItem[]> = {
  'el-manar': [
    { medicine: 'Amoxicilline 500 mg', threshold: 25, lots: [
      { code: 'AMX-241', quantity: 12, expiresInDays: 21 },
      { code: 'AMX-198', quantity: 4, expiresInDays: -10 },
    ] },
    { medicine: 'Insuline glargine', threshold: 15, lots: [
      { code: 'INS-520', quantity: 8, expiresInDays: 73 },
    ] },
    { medicine: 'Paracétamol 1 g', threshold: 40, lots: [
      { code: 'PAR-382', quantity: 120, expiresInDays: 85 },
      { code: 'PAR-410', quantity: 120, expiresInDays: 191 },
    ] },
    { medicine: 'Salbutamol 100 µg', threshold: 20, lots: [
      { code: 'SAL-307', quantity: 42, expiresInDays: 140 },
      { code: 'SAL-326', quantity: 53, expiresInDays: 212 },
    ] },
    { medicine: 'Ceftriaxone 1 g', threshold: 10, lots: [] },
    { medicine: 'Oméprazole 20 mg', threshold: 15, lots: [
      { code: 'OME-190', quantity: 22, expiresInDays: 26 },
      { code: 'OME-215', quantity: 18, expiresInDays: 120 },
    ] },
  ],
  ariana: [
    { medicine: 'Amoxicilline 500 mg', threshold: 25, lots: [
      { code: 'ARI-AMX-312', quantity: 64, expiresInDays: 140 },
      { code: 'ARI-AMX-327', quantity: 32, expiresInDays: 196 },
    ] },
    { medicine: 'Insuline glargine', threshold: 15, lots: [
      { code: 'ARI-INS-208', quantity: 23, expiresInDays: 47 },
    ] },
    { medicine: 'Paracétamol 1 g', threshold: 40, lots: [
      { code: 'ARI-PAR-511', quantity: 18, expiresInDays: 18 },
    ] },
    { medicine: 'Ceftriaxone 1 g', threshold: 10, lots: [
      { code: 'ARI-CEF-902', quantity: 31, expiresInDays: 145 },
    ] },
  ],
  'les-jasmins': [
    { medicine: 'Amoxicilline 500 mg', threshold: 25, lots: [
      { code: 'JAS-AMX-201', quantity: 21, expiresInDays: 24 },
    ] },
    { medicine: 'Insuline glargine', threshold: 15, lots: [] },
    { medicine: 'Paracétamol 1 g', threshold: 40, lots: [
      { code: 'JAS-PAR-362', quantity: 77, expiresInDays: 125 },
    ] },
    { medicine: 'Salbutamol 100 µg', threshold: 20, lots: [
      { code: 'JAS-SAL-498', quantity: 53, expiresInDays: 190 },
    ] },
    { medicine: 'Oméprazole 20 mg', threshold: 15, lots: [
      { code: 'JAS-OME-317', quantity: 10, expiresInDays: 15 },
    ] },
  ],
};
