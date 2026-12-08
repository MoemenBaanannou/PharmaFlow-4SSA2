export interface WorkspaceStatus {
  label: string;
  plural: string;
  tone: 'red' | 'violet' | 'green';
}

export interface WorkspaceRecord {
  id: string;
  title: string;
  context: string;
  value: string;
  status: number;
  date: string;
  note?: string;
}

export interface Workspace {
  icon: string;
  heading: string;
  description: string;
  focus: string;
  focusDescription: string;
  listTitle: string;
  columns: [string, string, string];
  prefix: string;
  statuses: [WorkspaceStatus, WorkspaceStatus, WorkspaceStatus];
  addLabel?: string;
  editLabel?: string;
  statusLabel?: string;
  valueOptions?: string[];
  recordAction?: { label: string; fromStatus: number; toStatus: number };
  rows: WorkspaceRecord[];
  related: { path: string; label: string };
}

export const status = (label: string, plural: string, tone: WorkspaceStatus['tone']): WorkspaceStatus => ({ label, plural, tone });

export function record(id: string, title: string, context: string, value: string, status: number, date: string, note?: string): WorkspaceRecord {
  return { id, title, context, value, status, date, note };
}
