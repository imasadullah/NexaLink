import { Component, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { SessionManager } from './core/session-manager.service';
import { ConfirmHostComponent } from './shared/confirm-host.component';
import { ToastHostComponent } from './shared/toast-host.component';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, ToastHostComponent, ConfirmHostComponent],
  templateUrl: './app.html',
  styleUrl: './app.css'
})
export class App {
  readonly session = inject(SessionManager);

  constructor() { this.session.start(); }
}
