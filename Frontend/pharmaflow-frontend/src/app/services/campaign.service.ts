import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import {
  Campaign,
  CampaignEvent,
  CampaignStats,
  CampaignStatus,
  Evaluation,
  Registration
} from '../models/campaign.model';

@Injectable({
  providedIn: 'root'
})
export class CampaignService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = `${environment.apiUrl}/campaigns`;

  getAllCampaigns(): Observable<Campaign[]> {
    return this.http.get<Campaign[]>(this.baseUrl);
  }

  getCampaignById(id: string): Observable<Campaign> {
    return this.http.get<Campaign>(`${this.baseUrl}/${id}`);
  }

  getCampaignsByStatus(status: CampaignStatus): Observable<Campaign[]> {
    return this.http.get<Campaign[]>(`${this.baseUrl}/status/${status}`);
  }

  createCampaign(campaign: Campaign): Observable<Campaign> {
    return this.http.post<Campaign>(this.baseUrl, campaign);
  }

  updateCampaign(id: string, campaign: Campaign): Observable<Campaign> {
    return this.http.put<Campaign>(`${this.baseUrl}/${id}`, campaign);
  }

  deleteCampaign(id: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }

  activateCampaign(id: string): Observable<Campaign> {
    return this.http.put<Campaign>(`${this.baseUrl}/${id}/activate`, {});
  }

  completeCampaign(id: string): Observable<Campaign> {
    return this.http.put<Campaign>(`${this.baseUrl}/${id}/complete`, {});
  }

  cancelCampaign(id: string): Observable<Campaign> {
    return this.http.put<Campaign>(`${this.baseUrl}/${id}/cancel`, {});
  }

  getCampaignStats(id: string): Observable<CampaignStats> {
    return this.http.get<CampaignStats>(`${this.baseUrl}/${id}/stats`);
  }

  getEventsByCampaign(campaignId: string): Observable<CampaignEvent[]> {
    return this.http.get<CampaignEvent[]>(`${this.baseUrl}/events/campaign/${campaignId}`);
  }

  getEventById(id: string): Observable<CampaignEvent> {
    return this.http.get<CampaignEvent>(`${this.baseUrl}/events/${id}`);
  }

  createEvent(event: CampaignEvent): Observable<CampaignEvent> {
    return this.http.post<CampaignEvent>(`${this.baseUrl}/events`, event);
  }

  updateEvent(id: string, event: CampaignEvent): Observable<CampaignEvent> {
    return this.http.put<CampaignEvent>(`${this.baseUrl}/events/${id}`, event);
  }

  deleteEvent(id: string): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/events/${id}`);
  }

  cancelEvent(id: string): Observable<CampaignEvent> {
    return this.http.put<CampaignEvent>(`${this.baseUrl}/events/${id}/cancel`, {});
  }

  registerParticipant(registration: Registration): Observable<Registration> {
    return this.http.post<Registration>(`${this.baseUrl}/registrations`, registration);
  }

  getRegistrationsByEvent(eventId: string): Observable<Registration[]> {
    return this.http.get<Registration[]>(`${this.baseUrl}/registrations/event/${eventId}`);
  }

  confirmRegistration(id: string): Observable<Registration> {
    return this.http.put<Registration>(`${this.baseUrl}/registrations/${id}/confirm`, {});
  }

  cancelRegistration(id: string): Observable<Registration> {
    return this.http.put<Registration>(`${this.baseUrl}/registrations/${id}/cancel`, {});
  }

  markAttended(id: string): Observable<Registration> {
    return this.http.put<Registration>(`${this.baseUrl}/registrations/${id}/attend`, {});
  }

  submitEvaluation(evaluation: Evaluation): Observable<Evaluation> {
    return this.http.post<Evaluation>(`${this.baseUrl}/evaluations`, evaluation);
  }

  getEvaluationsByEvent(eventId: string): Observable<Evaluation[]> {
    return this.http.get<Evaluation[]>(`${this.baseUrl}/evaluations/event/${eventId}`);
  }

  getAverageRating(eventId: string): Observable<{ averageRating: number }> {
    return this.http.get<{ averageRating: number }>(`${this.baseUrl}/evaluations/event/${eventId}/average`);
  }
}
