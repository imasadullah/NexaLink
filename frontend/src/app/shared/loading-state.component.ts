import { Component, Input } from '@angular/core';

@Component({
  selector: 'app-loading-state',
  standalone: true,
  template: `
    <div class="d-flex align-items-center gap-2 py-3" role="status" aria-live="polite">
      <span class="spinner-border spinner-border-sm" aria-hidden="true"></span>
      <span>{{ label }}</span>
    </div>
  `
})
export class LoadingStateComponent {
  @Input() label = 'Loading…';
}
