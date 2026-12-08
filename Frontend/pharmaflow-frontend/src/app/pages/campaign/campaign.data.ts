export const campaignKinds = {
  awareness: 'Sensibilisation',
  workshop: 'Atelier',
  screening: 'Dépistage',
} as const;

export type CampaignKind = keyof typeof campaignKinds;

export interface CampaignDetails {
  title: string;
  kind: CampaignKind;
  organizer: string;
  startsAt: string;
  location: string;
  capacity: number;
  description: string;
}

export interface Campaign extends CampaignDetails {
  id: number;
  cancelled: boolean;
}

export interface Registration {
  eventId: number;
  name: string;
  email: string;
}

function upcomingDate(days: number, time: string): string {
  const date = new Date();
  date.setDate(date.getDate() + days);
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  return `${date.getFullYear()}-${month}-${day}T${time}`;
}

export const sampleCampaigns: Campaign[] = [
  {
    id: 601, title: 'Comprendre le diabète', kind: 'screening', organizer: 'Pharmacie El Manar',
    startsAt: upcomingDate(5, '09:00'), location: 'Maison de quartier, El Manar, Tunis', capacity: 24,
    description: 'Une matinée de dépistage et d’échanges avec des professionnels de santé. L’équipe vous accueille pour parler de prévention et répondre à vos questions.', cancelled: false,
  },
  {
    id: 602, title: 'Le bon usage des antibiotiques', kind: 'awareness', organizer: 'Association Santé de Quartier',
    startsAt: upcomingDate(9, '14:30'), location: 'Espace associatif, La Marsa', capacity: 36,
    description: 'Découvrez quand les antibiotiques sont utiles et comment éviter les erreurs courantes. Une séance de questions-réponses est prévue à la fin de la rencontre.', cancelled: false,
  },
  {
    id: 603, title: 'Préparer sa trousse à pharmacie', kind: 'workshop', organizer: 'Pharmacie Ariana',
    startsAt: upcomingDate(13, '10:00'), location: 'Centre culturel, Ariana', capacity: 18,
    description: 'Un atelier pratique pour organiser les médicaments à la maison, vérifier les dates de péremption et préparer les produits utiles au quotidien.', cancelled: false,
  },
];

export const campaignDate = new Intl.DateTimeFormat('fr-TN', { dateStyle: 'full', timeStyle: 'short' });
export const campaignDay = new Intl.DateTimeFormat('fr-TN', { day: '2-digit' });
export const campaignMonth = new Intl.DateTimeFormat('fr-TN', { month: 'short' });
