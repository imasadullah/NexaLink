import { Component, Input } from '@angular/core';

@Component({
  selector: 'app-empty-state',
  standalone: true,
  template: `
    <section class="text-center border rounded p-4" aria-live="polite">
      <h2 class="h5">{{ title }}</h2>
      <p class="text-body-secondary mb-0">{{ message }}</p>
      <ng-content />
    </section>
  `
})
export class EmptyStateComponent {
  @Input() title = 'No items yet';
  @Input() message = 'When items are available, they will appear here.';
}
