import { Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { DataTableComponent } from './data-table.component';
import { DropdownComponent } from './dropdown.component';
import { EmptyStateComponent } from './empty-state.component';
import { FormFieldComponent } from './form-field.component';
import { LoadingStateComponent } from './loading-state.component';
import { ModalComponent } from './modal.component';
import { PaginationComponent } from './pagination.component';
import { StatusBadgeComponent } from './status-badge.component';
import { TabsComponent } from './tabs.component';

@Component({
  standalone: true,
  imports: [DataTableComponent, DropdownComponent, EmptyStateComponent, FormFieldComponent,
    LoadingStateComponent, ModalComponent, PaginationComponent, StatusBadgeComponent, TabsComponent],
  template: `
    <app-form-field label="Name" controlId="name" hint="Enter a name" [required]="true">
      <input id="name" />
    </app-form-field>
    <app-status-badge label="Active" tone="success" />
    <app-empty-state title="Nothing here" message="Create an item to get started." />
    <app-loading-state label="Loading records" />
    <app-data-table caption="People" [columns]="columns" [rows]="rows" sortKey="name" (sortChange)="sorted = $event" />
    <app-pagination [page]="2" [pageSize]="10" [total]="25" (pageChange)="page = $event" />
    <app-modal title="Details" [open]="modalOpen" (close)="modalClosed = true"><p>Modal content</p></app-modal>
    <app-tabs label="Profile sections" [tabs]="tabs" activeId="details" (activeIdChange)="activeTab = $event"><p>Tab content</p></app-tabs>
    <app-dropdown label="More" [items]="items" (itemSelected)="selected = $event.id" />
  `
})
class SharedComponentsHost {
  columns = [{ key: 'name', label: 'Name', sortable: true }, { key: 'count', label: 'Count', numeric: true }];
  rows = [{ publicId: 'row-1', name: 'Alice', count: 3 }];
  tabs = [{ id: 'details', label: 'Details' }, { id: 'history', label: 'History' }];
  items = [{ id: 'edit', label: 'Edit' }];
  sorted = '';
  page = 0;
  modalOpen = true;
  modalClosed = false;
  activeTab = '';
  selected = '';
}

describe('shared components', () => {
  let fixture: ComponentFixture<SharedComponentsHost>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [SharedComponentsHost] }).compileComponents();
    fixture = TestBed.createComponent(SharedComponentsHost);
    fixture.detectChanges();
  });

  it('associates a required field label and hint with its control', () => {
    const label = fixture.nativeElement.querySelector('label') as HTMLLabelElement;
    expect(label.htmlFor).toBe('name');
    expect(fixture.nativeElement.textContent).toContain('(required)');
    expect(fixture.nativeElement.textContent).toContain('Enter a name');
  });

  it('renders text alongside status color and provides empty and loading states', () => {
    expect(fixture.nativeElement.querySelector('.badge').textContent.trim()).toBe('Active');
    expect(fixture.nativeElement.querySelector('app-empty-state').textContent).toContain('Create an item');
    expect(fixture.nativeElement.querySelector('[role="status"]').textContent).toContain('Loading records');
  });

  it('renders table data, exposes sorting, and reports pagination changes', () => {
    expect(fixture.nativeElement.querySelector('table caption').textContent).toContain('People');
    expect(fixture.nativeElement.querySelector('tbody').textContent).toContain('Alice');
    fixture.nativeElement.querySelector('thead button').click();
    fixture.nativeElement.querySelector('[aria-label="Next page"]').click();
    fixture.detectChanges();
    expect(fixture.componentInstance.sorted).toBe('name');
    expect(fixture.componentInstance.page).toBe(3);
    expect(fixture.nativeElement.textContent).toContain('11–20 of 25');
  });

  it('provides accessible modal and tab selection and emits dropdown actions', () => {
    expect(fixture.nativeElement.querySelector('[role="dialog"]').getAttribute('aria-modal')).toBe('true');
    fixture.nativeElement.querySelector('#app-tabs-tab-history').click();
    fixture.nativeElement.querySelector('#app-dropdown-toggle').click();
    fixture.detectChanges();
    fixture.nativeElement.querySelector('[role="menuitem"]').click();
    fixture.detectChanges();
    expect(fixture.componentInstance.activeTab).toBe('history');
    expect(fixture.componentInstance.selected).toBe('edit');
    expect(fixture.nativeElement.querySelector('[role="tabpanel"]').getAttribute('aria-labelledby')).toBe('app-tabs-tab-history');
  });
});
