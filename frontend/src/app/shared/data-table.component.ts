import { Component, EventEmitter, Input, Output } from '@angular/core';

export interface DataTableColumn {
  key: string;
  label: string;
  numeric?: boolean;
  sortable?: boolean;
}

@Component({
  selector: 'app-data-table',
  standalone: true,
  template: `
    <div class="table-responsive">
      <table class="table table-hover align-middle">
        <caption class="visually-hidden">{{ caption }}</caption>
        <thead class="table-light"><tr>
          @for (column of columns; track column.key) {
            <th scope="col" [class.text-end]="column.numeric" [attr.aria-sort]="sortDirection(column.key)">
              @if (column.sortable) {
                <button type="button" class="btn btn-link p-0 text-reset text-decoration-none"
                  (click)="sortChange.emit(column.key)">{{ column.label }} <span aria-hidden="true">{{ sortIndicator(column.key) }}</span></button>
              } @else { {{ column.label }} }
            </th>
          }
        </tr></thead>
        <tbody>
          @if (loading) {
            <tr><td [attr.colspan]="columns.length || 1"><span role="status">{{ loadingLabel }}</span></td></tr>
          } @else if (rows.length === 0) {
            <tr><td [attr.colspan]="columns.length || 1"><div class="py-3"><strong>{{ emptyTitle }}</strong><div class="text-body-secondary">{{ emptyMessage }}</div></div></td></tr>
          } @else {
            @for (row of rows; track trackBy(row, $index)) {
              <tr>@for (column of columns; track column.key) {
                <td [class.text-end]="column.numeric">{{ cellValue(row, column.key) }}</td>
              }</tr>
            }
          }
        </tbody>
      </table>
    </div>
  `
})
export class DataTableComponent {
  @Input() caption = 'Records';
  @Input() columns: DataTableColumn[] = [];
  @Input() rows: Record<string, unknown>[] = [];
  @Input() loading = false;
  @Input() loadingLabel = 'Loading records…';
  @Input() emptyTitle = 'No records found';
  @Input() emptyMessage = 'Try changing the filters or create a record.';
  @Input() sortKey = '';
  @Input() sortOrder: 'asc' | 'desc' = 'asc';
  @Output() sortChange = new EventEmitter<string>();

  trackBy(row: Record<string, unknown>, index: number): unknown { return row['publicId'] ?? row['id'] ?? index; }
  cellValue(row: Record<string, unknown>, key: string): string { return row[key] == null ? '—' : String(row[key]); }
  sortDirection(key: string): 'ascending' | 'descending' | 'none' {
    return this.sortKey === key ? (this.sortOrder === 'asc' ? 'ascending' : 'descending') : 'none';
  }
  sortIndicator(key: string): string { return this.sortKey === key ? (this.sortOrder === 'asc' ? '↑' : '↓') : '↕'; }
}
