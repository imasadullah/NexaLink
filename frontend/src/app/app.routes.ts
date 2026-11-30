import { Routes } from '@angular/router';
import { authGuard } from './core/auth.guard';
import { LoginComponent } from './features/auth/login.component';
import { ChangePasswordComponent } from './features/auth/change-password.component';
import { NotPermittedComponent } from './features/auth/not-permitted.component';
import { ShellComponent } from './layout/shell.component';

export const routes: Routes = [
  { path: 'login', component: LoginComponent, canActivate: [authGuard] },
  { path: 'change-password', component: ChangePasswordComponent, canActivate: [authGuard] },
  { path: 'not-permitted', component: NotPermittedComponent, canActivate: [authGuard] },
  { path: '', component: ShellComponent, canActivate: [authGuard], children: [
    { path: '', loadComponent: () => import('./features/home/home.component').then(module => module.HomeComponent) }
  ] },
  { path: 'logout', loadComponent: () => import('./features/auth/logout.component').then(module => module.LogoutComponent) },
  { path: '**', redirectTo: '' }
];
