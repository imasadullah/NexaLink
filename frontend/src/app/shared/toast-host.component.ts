import { Component, inject } from '@angular/core';
import { ToastService } from '../core/toast.service';

@Component({
  selector: 'app-toast-host',
  standalone: true,
  template: `
    <div class="toast-stack" aria-live="polite" aria-relevant="additions text">
      @for (toast of toasts.messages(); track toast.id) {
        <div class="alert shadow-sm mb-0" [class.alert-success]="toast.kind === 'success'"
          [class.alert-danger]="toast.kind === 'error'" [class.alert-info]="toast.kind === 'info'"
          role="status">
          <span>{{ toast.message }}</span>
          <button class="btn-close ms-3" type="button" aria-label="Dismiss notification" (click)="toasts.dismiss(toast.id)"></button>
        </div>
      }
    </div>
  `,
  styles: [`.toast-stack { position: fixed; z-index: 1100; inset: 1rem 1rem auto auto; display: grid; gap: .5rem; width: min(24rem, calc(100vw - 2rem)); } .toast-stack .alert { display: flex; align-items: center; justify-content: space-between; }`]
})
export class ToastHostComponent {
  readonly toasts = inject(ToastService);
}
