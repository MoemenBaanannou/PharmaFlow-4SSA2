import { Component } from '@angular/core';

import { EmergencyWorkspace } from './emergency-workspace';

@Component({
  selector: 'app-emergency',
  imports: [EmergencyWorkspace],
  templateUrl: './emergency.html',
})
export class EmergencyDashboard {}
