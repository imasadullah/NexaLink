import { Component, EventEmitter, HostListener, Input, Output } from '@angular/core';

@Component({
  selector: 'app-modal',
  standalone: true,
  template: `
    @if (open) {
      <div class="modal-backdrop show" (click)="backdropClick($event)">
        <section class="modal d-block" role="dialog" aria-modal="true" [attr.aria-labelledby]="id + '-title'">
          <div class="modal-dialog modal-dialog-centered" [class.modal-lg]="size === 'large'">
            <div class="modal-content">
              <header class="modal-header">
                <h2 class="modal-title fs-5" [id]="id + '-title'">{{ title }}</h2>
                <button type="button" class="btn-close" aria-label="Close dialog" (click)="close.emit()"></button>
              </header>
              <div class="modal-body"><ng-content /></div>
              @if (showFooter) { <footer class="modal-footer"><ng-content select="[modal-footer]" /></footer> }
            </div>
          </div>
        </section>
      </div>
    }
  `
})
export class ModalComponent {
  @Input() id = 'app-modal';
  @Input() title = '';
  @Input() open = false;
  @Input() size: 'small' | 'medium' | 'large' = 'medium';
  @Input() showFooter = false;
  @Output() close = new EventEmitter<void>();

  @HostListener('document:keydown.escape') onEscape(): void { if (this.open) this.close.emit(); }
  backdropClick(event: MouseEvent): void { if (event.target === event.currentTarget) this.close.emit(); }
}
