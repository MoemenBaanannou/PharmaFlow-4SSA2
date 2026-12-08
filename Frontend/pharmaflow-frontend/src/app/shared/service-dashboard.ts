import { Component, computed, inject, Injectable, input, signal, WritableSignal } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { RouterLink } from '@angular/router';

import { Workspace, WorkspaceRecord } from './workspace';

const normalize = (value: string) => value.toLowerCase().normalize('NFD').replace(/\p{Diacritic}/gu, '');

interface SamplePage {
  records: WritableSignal<WorkspaceRecord[]>;
  nextId: number;
}

@Injectable({ providedIn: 'root' })
class SampleRecords {
  private readonly pages = new Map<string, SamplePage>();

  recordsFor(workspace: Workspace): SamplePage {
    const existing = this.pages.get(workspace.prefix);
    if (existing) return existing;

    const lastId = Math.max(0, ...workspace.rows.map(record => Number(record.id.split('-')[1])));
    const page = { records: signal(workspace.rows), nextId: lastId + 1 };
    this.pages.set(workspace.prefix, page);
    return page;
  }
}

@Component({
  selector: 'app-service-dashboard',
  imports: [NgTemplateOutlet, RouterLink],
  templateUrl: './service-dashboard.html',
  styleUrl: './workspace.css',
})
export class ServiceDashboard {
  readonly workspace = input.required<Workspace>();
  private readonly samples = inject(SampleRecords);
  private readonly recordStore = computed(() => this.samples.recordsFor(this.workspace()));
  protected readonly records = computed(() => this.recordStore().records());
  protected readonly statusIcons = { red: '!', violet: '◷', green: '✓' };
  protected readonly search = signal('');
  protected readonly statusFilter = signal<number | null>(null);
  protected readonly selectedId = signal<string | null>(null);
  protected readonly detailMode = signal<'view' | 'edit' | 'delete'>('view');
  protected readonly selected = computed(() => this.records().find(record => record.id === this.selectedId()));

  protected readonly counts = computed(() => {
    const records = this.records();
    return this.workspace().statuses.map((_, index) => records.filter(record => record.status === index).length);
  });

  protected readonly visible = computed(() => {
    const filter = this.statusFilter();
    const search = normalize(this.search().trim());
    return this.records().filter(record =>
      (filter === null || record.status === filter)
      && normalize(`${record.id} ${record.title} ${record.context} ${record.value}`).includes(search),
    );
  });

  protected selectPriority(list: HTMLElement): void {
    this.statusFilter.set(0);
    this.search.set('');
    list.scrollIntoView({ block: 'start' });
  }

  protected showDetails(id: string, dialog: HTMLDialogElement): void {
    this.selectedId.set(id);
    this.detailMode.set('view');
    dialog.showModal();
  }

  protected applyRecordAction(id: string): void {
    const action = this.workspace().recordAction;
    if (!action) return;

    this.recordStore().records.update(records => records.map(record =>
      record.id === id && record.status === action.fromStatus
        ? { ...record, status: action.toStatus }
        : record,
    ));
  }

  protected remove(id: string, dialog: HTMLDialogElement): void {
    dialog.close();
    this.recordStore().records.update(records => records.filter(record => record.id !== id));
    this.selectedId.set(null);
  }

  protected save(event: SubmitEvent, form: HTMLFormElement, dialog: HTMLDialogElement, editing?: WorkspaceRecord): void {
    event.preventDefault();
    const fields = new FormData(form);
    const title = String(fields.get('title') ?? '').trim();
    const context = String(fields.get('context') ?? '').trim();
    const value = String(fields.get('value') ?? '').trim();
    const status = Number(fields.get('status'));
    const note = String(fields.get('note') ?? '').trim();

    const workspace = this.workspace();
    if (!title || !context || !value || !workspace.statuses[status]
      || (workspace.valueOptions && !workspace.valueOptions.includes(value))) return;

    const store = this.recordStore();
    const fieldsToSave = { title, context, value, status, note };
    if (editing) {
      store.records.update(records => records.map(record =>
        record.id === editing.id ? { ...record, ...fieldsToSave } : record,
      ));
      this.detailMode.set('view');
      return;
    }

    const date = new Intl.DateTimeFormat('fr-FR', { day: '2-digit', month: 'short' }).format(new Date());
    const id = `${this.workspace().prefix}-${store.nextId++}`;
    store.records.update(records => [{ id, date, ...fieldsToSave }, ...records]);
    this.statusFilter.set(null);
    this.search.set('');
    form.reset();
    dialog.close();
  }
}
