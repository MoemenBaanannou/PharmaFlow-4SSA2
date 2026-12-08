import { Component } from '@angular/core';

import { ServiceDashboard } from '../../shared/service-dashboard';
import { workspace } from './inventory.data';

@Component({
  selector: 'app-inventory-page',
  imports: [ServiceDashboard],
  template: '<app-service-dashboard [workspace]="workspace" />',
})
export class InventoryPage {
  protected readonly workspace = workspace;
}
