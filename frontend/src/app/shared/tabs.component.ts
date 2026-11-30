import { Component, EventEmitter, Input, Output } from '@angular/core';

export interface TabItem { id: string; label: string; disabled?: boolean; }

@Component({
  selector: 'app-tabs',
  standalone: true,
  template: `
    <div class="nav nav-tabs" role="tablist" [attr.aria-label]="label">
      @for (tab of tabs; track tab.id) {
        <button type="button" class="nav-link" role="tab" [class.active]="tab.id === activeId"
          [attr.aria-selected]="tab.id === activeId" [attr.aria-controls]="panelId(tab.id)"
          [id]="tabId(tab.id)" [disabled]="tab.disabled" (click)="select(tab)">{{ tab.label }}</button>
      }
    </div>
    <section class="pt-3" role="tabpanel" [id]="panelId(activeId)" [attr.aria-labelledby]="tabId(activeId)">
      <ng-content />
    </section>
  `
})
export class TabsComponent {
  @Input() id = 'app-tabs';
  @Input() label = 'Sections';
  @Input() tabs: TabItem[] = [];
  @Input() activeId = '';
  @Output() activeIdChange = new EventEmitter<string>();

  tabId(id: string): string { return `${this.id}-tab-${id}`; }
  panelId(id: string): string { return `${this.id}-panel-${id}`; }
  select(tab: TabItem): void { if (!tab.disabled) { this.activeId = tab.id; this.activeIdChange.emit(tab.id); } }
}
