import { Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { EmptyStateComponent } from './empty-state.component';
import { FormFieldComponent } from './form-field.component';
import { LoadingStateComponent } from './loading-state.component';
import { StatusBadgeComponent } from './status-badge.component';

@Component({
  standalone: true,
  imports: [EmptyStateComponent, FormFieldComponent, LoadingStateComponent, StatusBadgeComponent],
  template: `
    <app-form-field label="Name" controlId="name" hint="Enter a name" [required]="true">
      <input id="name" />
    </app-form-field>
    <app-status-badge label="Active" tone="success" />
    <app-empty-state title="Nothing here" message="Create an item to get started." />
    <app-loading-state label="Loading records" />
  `
})
class SharedComponentsHost {}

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
});
