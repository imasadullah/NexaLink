import { HttpErrorResponse } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { AuthService } from '../../core/auth.service';
import { ChangePasswordComponent } from './change-password.component';
import { LoginComponent } from './login.component';

describe('auth pages', () => {
  let login: ComponentFixture<LoginComponent>;
  let changePassword: ComponentFixture<ChangePasswordComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [LoginComponent, ChangePasswordComponent],
      providers: [provideRouter([]), {
        provide: AuthService,
        useValue: {
          login: async () => { throw new HttpErrorResponse({ status: 401 }); },
          changePassword: async () => undefined,
          logout: async () => undefined
        }
      }]
    }).compileComponents();
    login = TestBed.createComponent(LoginComponent);
    changePassword = TestBed.createComponent(ChangePasswordComponent);
    login.detectChanges();
    changePassword.detectChanges();
  });

  it('uses a centered Bootstrap card and FormField for every login field', () => {
    const page = login.nativeElement as HTMLElement;
    expect(page.querySelector('main')?.className).toContain('justify-content-center');
    expect(page.querySelector('.card')).toBeTruthy();
    expect(page.querySelectorAll('app-form-field').length).toBe(2);
    expect(page.querySelector('label[for="username"]')?.textContent).toContain('Username');
    expect(page.querySelector('label[for="password"]')?.textContent).toContain('Password');
  });

  it('keeps the generic login error accessible and exposes submit busy state', async () => {
    await login.componentInstance.submit();
    login.detectChanges();
    const alert = login.nativeElement.querySelector('[role="alert"]') as HTMLElement;
    expect(alert.textContent).toContain('Username or password incorrect.');
    expect(alert.getAttribute('aria-live')).toBe('assertive');

    login.componentInstance.busy.set(true);
    login.detectChanges();
    const button = login.nativeElement.querySelector('button[type="submit"]') as HTMLButtonElement;
    expect(button.disabled).toBe(true);
    expect(button.getAttribute('aria-busy')).toBe('true');
    expect(button.textContent).toContain('Signing in');
  });

  it('uses FormField for every forced-change field and shows the backend password policy', () => {
    const page = changePassword.nativeElement as HTMLElement;
    expect(page.querySelector('.card')).toBeTruthy();
    expect(page.querySelectorAll('app-form-field').length).toBe(3);
    expect(page.querySelector('label[for="current-password"]')?.textContent).toContain('Current password');
    expect(page.querySelector('label[for="new-password"]')?.textContent).toContain('New password');
    expect(page.querySelector('label[for="confirm-password"]')?.textContent).toContain('Confirm new password');
    expect(page.textContent).toContain('at least 8 characters');
    expect(page.textContent).toContain('common passwords and your username');
    expect(page.textContent).toContain('last 3 passwords cannot be reused');
  });

  it('shows a mismatched confirmation inline with an accessible alert role', () => {
    changePassword.componentInstance.newPassword = 'a-new-password';
    changePassword.componentInstance.confirmation = 'different-password';
    changePassword.detectChanges();
    const alert = changePassword.nativeElement.querySelector('app-form-field [role="alert"]') as HTMLElement;
    expect(alert.textContent).toContain('do not match');
  });
});
