import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { App } from './app';
import { routes } from './app.routes';
import { AuthService } from './core/auth.service';
import { AuthProfile } from './core/auth.models';
import { SessionManager } from './core/session-manager.service';
import { ToastService } from './core/toast.service';
import { ConfirmService } from './core/confirm.service';

describe('App', () => {
  const forcedProfile = {
    id: 'fake-user', username: 'owner', fullName: 'Test Owner', employeeId: null,
    roles: ['Owner'], permissions: [], mustChangePassword: true, sessionId: 1,
    recentlyAuthenticated: false, createdAt: '', lastActivityAt: '', idleExpiresAt: '', absoluteExpiresAt: ''
  } as AuthProfile;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter(routes), {
        provide: AuthService,
        useValue: { initialize: async () => forcedProfile, hasPermission: () => false }
      }, {
        provide: SessionManager,
        useValue: { start: () => undefined, warningVisible: () => false, secondsRemaining: () => 0, busy: () => false,
          expire: async () => undefined, continueSession: async () => undefined }
      }]
    }).compileComponents();
  });

  it('should create the app', () => {
    const fixture = TestBed.createComponent(App);
    const app = fixture.componentInstance;
    expect(app).toBeTruthy();
  });

  it('renders the routed application shell', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('router-outlet')).toBeTruthy();
  });

  it('redirects a forced password change session when login is entered directly', async () => {
    const router = TestBed.inject(Router);
    await router.navigateByUrl('/login');
    expect(router.url).toBe('/change-password');
  });

  it('adds and dismisses toast notifications', () => {
    const toasts = TestBed.inject(ToastService);
    toasts.show('Saved', 'success', 0);
    const id = toasts.messages()[0].id;
    expect(toasts.messages()[0].message).toBe('Saved');
    toasts.dismiss(id);
    expect(toasts.messages()).toEqual([]);
  });

  it('resolves confirmation requests with the selected action', async () => {
    const confirmations = TestBed.inject(ConfirmService);
    const result = confirmations.confirm('Delete this draft?', 'Delete draft', 'Delete');
    expect(confirmations.request()?.confirmLabel).toBe('Delete');
    confirmations.finish(false);
    expect(await result).toBe(false);
    expect(confirmations.request()).toBeNull();
  });
});
