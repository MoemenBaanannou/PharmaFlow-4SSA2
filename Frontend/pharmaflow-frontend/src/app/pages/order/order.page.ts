import { Component } from '@angular/core';

import { ServiceDashboard } from '../../shared/service-dashboard';
import { workspace } from './order.data';

@Component({
  selector: 'app-order-page',
  imports: [ServiceDashboard],
  template: '<app-service-dashboard [workspace]="workspace" />',
})
export class OrderPage {
  protected readonly workspace = workspace;
}
