import { Component } from '@angular/core';

@Component({
  standalone: true,
  template: `<section aria-labelledby="dashboard-title">
    <p class="text-primary text-uppercase small fw-semibold mb-1">Workspace</p>
    <h1 id="dashboard-title" class="h3 mb-3">Dashboard</h1>
    <div class="card"><div class="card-body"><p class="text-body-secondary mb-0">Your local workspace is ready.</p></div></div>
  </section>`
})
export class HomeComponent {}
