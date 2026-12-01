import { Routes } from '@angular/router';
import { CampaignListComponent } from './campaigns/campaign-list/campaign-list.component';
import { CampaignFormComponent } from './campaigns/campaign-form/campaign-form.component';
import { CampaignDetailComponent } from './campaigns/campaign-detail/campaign-detail.component';
import { EventFormComponent } from './campaigns/event-form/event-form.component';
import { EventDetailComponent } from './campaigns/event-detail/event-detail.component';

export const routes: Routes = [
  { path: '', redirectTo: 'campaigns', pathMatch: 'full' },
  { path: 'campaigns', component: CampaignListComponent },
  { path: 'campaigns/new', component: CampaignFormComponent },
  { path: 'campaigns/events/:id', component: EventDetailComponent },
  { path: 'campaigns/:id', component: CampaignDetailComponent },
  { path: 'campaigns/:id/edit', component: CampaignFormComponent },
  { path: 'campaigns/:id/events/new', component: EventFormComponent }
];
