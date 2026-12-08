import { Component } from '@angular/core';

import { ServiceDashboard } from '../../shared/service-dashboard';
import { workspace } from './supplier.data';

@Component({
  selector: 'app-supplier-page',
  imports: [ServiceDashboard],
  template: '<app-service-dashboard [workspace]="workspace" />',
})
export class SupplierPage {
  protected readonly workspace = workspace;
}
