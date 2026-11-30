import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth.service';

@Component({
  standalone: true,
  imports: [RouterLink],
  template: `<main class="container py-5">
    <header class="d-flex justify-content-between align-items-center mb-5">
      <div><p class="text-primary text-uppercase small fw-semibold mb-1">NexaLink</p><h1 class="h3 mb-0">ISP Operations &amp; Management</h1></div>
      <div class="text-end"><span class="d-block">{{ auth.profile()?.fullName }}</span><a routerLink="/logout">Sign out</a></div>
    </header>
    @if (auth.profile()?.mustChangePassword) { <p class="alert alert-warning">You must change your password before continuing.</p> }
    <p class="text-body-secondary">Your local workspace is ready.</p>
  </main>`
})
export class HomeComponent { readonly auth = inject(AuthService); }
