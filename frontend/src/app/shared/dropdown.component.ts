import { Component, EventEmitter, Input, Output } from '@angular/core';

export interface DropdownItem { id: string; label: string; disabled?: boolean; dividerBefore?: boolean; }

@Component({
  selector: 'app-dropdown',
  standalone: true,
  template: `
    <div class="dropdown" (keydown.escape)="open = false">
      <button type="button" class="btn btn-outline-secondary dropdown-toggle" [id]="id + '-toggle'"
        aria-haspopup="true" [attr.aria-expanded]="open" (click)="open = !open">{{ label }}</button>
      @if (open) {
        <ul class="dropdown-menu show" role="menu" [attr.aria-labelledby]="id + '-toggle'">
          @for (item of items; track item.id) {
            @if (item.dividerBefore) { <li><hr class="dropdown-divider" /></li> }
            <li role="none"><button type="button" class="dropdown-item" role="menuitem" [disabled]="item.disabled"
              (click)="choose(item)">{{ item.label }}</button></li>
          }
        </ul>
      }
    </div>
  `
})
export class DropdownComponent {
  @Input() id = 'app-dropdown';
  @Input() label = 'Actions';
  @Input() items: DropdownItem[] = [];
  @Output() itemSelected = new EventEmitter<DropdownItem>();
  open = false;

  choose(item: DropdownItem): void { if (!item.disabled) { this.open = false; this.itemSelected.emit(item); } }
}
