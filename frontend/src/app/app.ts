import { Component, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { SessionManager } from './core/session-manager.service';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet],
  templateUrl: './app.html',
  styleUrl: './app.css'
})
export class App {
  readonly session = inject(SessionManager);

  constructor() { this.session.start(); }
}
