import { Component } from '@angular/core';

import { ServiceDashboard } from '../../shared/service-dashboard';
import { workspace } from './delivery.data';

@Component({
  selector: 'app-delivery-page',
  imports: [ServiceDashboard],
  template: '<app-service-dashboard [workspace]="workspace" />',
})
export class DeliveryPage {
  protected readonly workspace = workspace;
}
