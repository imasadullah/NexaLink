import { Component, EventEmitter, Input, Output } from '@angular/core';

@Component({
  selector: 'app-pagination',
  standalone: true,
  template: `
    <nav class="d-flex flex-wrap align-items-center justify-content-between gap-3" aria-label="Table pagination">
      <div class="d-flex align-items-center gap-2">
        <label [for]="id + '-size'">Rows per page</label>
        <select class="form-select form-select-sm w-auto" [id]="id + '-size'" [value]="pageSize" (change)="changeSize($event)">
          @for (size of pageSizes; track size) { <option [value]="size" [selected]="size === pageSize">{{ size }}</option> }
        </select>
        <span class="text-body-secondary" aria-live="polite">{{ rangeText }}</span>
      </div>
      <ul class="pagination pagination-sm mb-0">
        <li class="page-item" [class.disabled]="page <= 1"><button type="button" class="page-link" aria-label="Previous page" [disabled]="page <= 1" (click)="pageChange.emit(page - 1)">Previous</button></li>
        <li class="page-item disabled"><span class="page-link" aria-current="page">Page {{ page }} of {{ pageCount }}</span></li>
        <li class="page-item" [class.disabled]="page >= pageCount"><button type="button" class="page-link" aria-label="Next page" [disabled]="page >= pageCount" (click)="pageChange.emit(page + 1)">Next</button></li>
      </ul>
    </nav>
  `
})
export class PaginationComponent {
  @Input() id = 'table-pagination';
  @Input() page = 1;
  @Input() pageSize = 20;
  @Input() total = 0;
  @Input() pageSizes = [10, 20, 50, 100];
  @Output() pageChange = new EventEmitter<number>();
  @Output() pageSizeChange = new EventEmitter<number>();

  get pageCount(): number { return Math.max(1, Math.ceil(this.total / this.pageSize)); }
  get rangeText(): string {
    const start = this.total === 0 ? 0 : (this.page - 1) * this.pageSize + 1;
    return `${start}–${Math.min(this.page * this.pageSize, this.total)} of ${this.total}`;
  }
  changeSize(event: Event): void { this.pageSizeChange.emit(Number((event.target as HTMLSelectElement).value)); }
}
