import { Component } from '@angular/core';

import { ServiceDashboard } from '../../shared/service-dashboard';
import { workspace } from './notification.data';

@Component({
  selector: 'app-notification-page',
  imports: [ServiceDashboard],
  template: '<app-service-dashboard [workspace]="workspace" />',
})
export class NotificationPage {
  protected readonly workspace = workspace;
}
