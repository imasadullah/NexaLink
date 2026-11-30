import { Component, inject } from '@angular/core';
import { ConfirmService } from '../core/confirm.service';

@Component({
  selector: 'app-confirm-host',
  standalone: true,
  template: `
    @if (confirm.request(); as request) {
      <div class="confirm-backdrop" (click)="confirm.finish(false)" (keydown.escape)="confirm.finish(false)">
        <section class="confirm-dialog" role="alertdialog" aria-modal="true" aria-labelledby="confirm-title" aria-describedby="confirm-message" (click)="$event.stopPropagation()">
          <h2 id="confirm-title" class="h5">{{ request.title }}</h2>
          <p id="confirm-message">{{ request.message }}</p>
          <div class="d-flex justify-content-end gap-2">
            <button class="btn btn-outline-secondary" type="button" (click)="confirm.finish(false)">Cancel</button>
            <button class="btn btn-primary" type="button" (click)="confirm.finish(true)">{{ request.confirmLabel }}</button>
          </div>
        </section>
      </div>
    }
  `,
  styles: [`.confirm-backdrop { position: fixed; inset: 0; z-index: 1090; display: grid; place-items: center; padding: 1rem; background: rgb(0 0 0 / 45%); } .confirm-dialog { width: min(100%, 32rem); padding: 1.5rem; border-radius: 6px; background: #fff; box-shadow: 0 .5rem 2rem rgb(0 0 0 / 20%); }`]
})
export class ConfirmHostComponent {
  readonly confirm = inject(ConfirmService);
}
