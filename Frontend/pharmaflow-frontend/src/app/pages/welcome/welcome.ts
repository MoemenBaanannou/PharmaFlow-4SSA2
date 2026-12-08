import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

import { accessPath, workspaceAccess } from '../../shared/workspace-access';

@Component({
  selector: 'app-welcome',
  imports: [RouterLink],
  templateUrl: './welcome.html',
})
export class WelcomePage {
  protected readonly workspaces = Object.values(workspaceAccess).map(workspace => ({
    ...workspace,
    login: accessPath(workspace.role, 'login'),
  }));

  protected showWorkspaces(event: MouseEvent, section: HTMLElement): void {
    if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;

    event.preventDefault();
    section.focus({ preventScroll: true });
    section.scrollIntoView({ block: 'start' });
  }
}
