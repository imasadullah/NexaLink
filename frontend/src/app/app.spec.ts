import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { App } from './app';
import { routes } from './app.routes';
import { AuthService } from './core/auth.service';
import { AuthProfile } from './core/auth.models';
import { SessionManager } from './core/session-manager.service';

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
});
