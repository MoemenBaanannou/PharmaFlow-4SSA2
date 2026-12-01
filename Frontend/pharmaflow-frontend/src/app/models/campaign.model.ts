export enum CampaignStatus {
  DRAFT = 'DRAFT',
  ACTIVE = 'ACTIVE',
  COMPLETED = 'COMPLETED',
  CANCELLED = 'CANCELLED'
}

export enum EventStatus {
  SCHEDULED = 'SCHEDULED',
  ONGOING = 'ONGOING',
  COMPLETED = 'COMPLETED',
  CANCELLED = 'CANCELLED'
}

export enum RegistrationStatus {
  PENDING = 'PENDING',
  CONFIRMED = 'CONFIRMED',
  CANCELLED = 'CANCELLED',
  ATTENDED = 'ATTENDED'
}

export interface Campaign {
  id?: string;
  title: string;
  description: string;
  objective: string;
  startDate: string;
  endDate: string;
  status?: CampaignStatus;
  targetAudience: string;
  createdBy?: string;
  createdAt?: string;
  updatedAt?: string;
}

export interface CampaignEvent {
  id?: string;
  campaignId: string;
  title: string;
  description?: string;
  eventDate: string;
  startTime: string;
  endTime: string;
  location: string;
  maxParticipants: number;
  currentParticipants?: number;
  status?: EventStatus;
}

export interface Registration {
  id?: string;
  eventId: string;
  participantId: string;
  registrationDate?: string;
  status?: RegistrationStatus;
  attendedAt?: string;
}

export interface Evaluation {
  id?: string;
  eventId: string;
  participantId: string;
  rating: number;
  comment?: string;
  submittedAt?: string;
}

export interface CampaignStats {
  totalEvents: number;
  totalRegistrations: number;
  averageRating: number;
  completionRate: number;
}
