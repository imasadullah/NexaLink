import { Component, Input } from '@angular/core';

@Component({
  selector: 'app-form-field',
  standalone: true,
  template: `
    <div class="form-field">
      <label class="form-label" [for]="controlId">
        {{ label }}
        @if (required) { <span class="text-danger" aria-hidden="true">*</span> }
        @if (required) { <span class="visually-hidden"> (required)</span> }
      </label>
      <ng-content />
      @if (hint && !error) { <div class="form-text">{{ hint }}</div> }
      @if (error) { <div class="invalid-feedback d-block" role="alert">{{ error }}</div> }
    </div>
  `
})
export class FormFieldComponent {
  @Input({ required: true }) label = '';
  @Input({ required: true }) controlId = '';
  @Input() hint = '';
  @Input() error = '';
  @Input() required = false;
}
