import { Component, Input } from '@angular/core';

export type StatusTone = 'neutral' | 'success' | 'warning' | 'danger' | 'info';

@Component({
  selector: 'app-status-badge',
  standalone: true,
  template: `<span class="badge rounded-pill" [class.text-bg-secondary]="tone === 'neutral'"
    [class.text-bg-success]="tone === 'success'" [class.text-bg-warning]="tone === 'warning'"
    [class.text-bg-danger]="tone === 'danger'" [class.text-bg-info]="tone === 'info'">{{ label }}</span>`
})
export class StatusBadgeComponent {
  @Input({ required: true }) label = '';
  @Input() tone: StatusTone = 'neutral';
}
