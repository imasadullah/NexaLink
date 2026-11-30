import { Injectable, signal } from '@angular/core';

export interface ConfirmationRequest { title: string; message: string; confirmLabel: string; }

@Injectable({ providedIn: 'root' })
export class ConfirmService {
  readonly request = signal<ConfirmationRequest | null>(null);
  private settle: ((confirmed: boolean) => void) | null = null;

  confirm(message: string, title = 'Please confirm', confirmLabel = 'Confirm'): Promise<boolean> {
    if (this.settle) this.finish(false);
    this.request.set({ title, message, confirmLabel });
    return new Promise(resolve => { this.settle = resolve; });
  }

  finish(confirmed: boolean): void {
    const settle = this.settle;
    this.settle = null;
    this.request.set(null);
    settle?.(confirmed);
  }
}
