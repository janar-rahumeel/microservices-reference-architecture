import { TestBed } from '@angular/core/testing';
import { Subject } from 'rxjs';
import { OAuthEvent, OAuthService } from 'angular-oauth2-oidc';
import { authConfig } from './auth.config';
import { AuthService } from './auth.service';

describe('AuthService', () => {
  const tokenPayload: Record<string, unknown> = { sub: 'user-1', preferred_username: 'mra' };
  const accessToken: string = `header.${btoa(JSON.stringify(tokenPayload))}.signature`;

  let oAuthEventSubject: Subject<OAuthEvent>;
  let oAuthService: {
    events: Subject<OAuthEvent>;
    configure: ReturnType<typeof vi.fn>;
    loadDiscoveryDocumentAndTryLogin: ReturnType<typeof vi.fn>;
    setupAutomaticSilentRefresh: ReturnType<typeof vi.fn>;
    initLoginFlow: ReturnType<typeof vi.fn>;
    logOut: ReturnType<typeof vi.fn>;
    getAccessToken: ReturnType<typeof vi.fn>;
    hasValidAccessToken: ReturnType<typeof vi.fn>;
    getIdentityClaims: ReturnType<typeof vi.fn>;
  };
  let authService: AuthService;

  beforeEach(() => {
    oAuthEventSubject = new Subject<OAuthEvent>();
    oAuthService = {
      events: oAuthEventSubject,
      configure: vi.fn(),
      loadDiscoveryDocumentAndTryLogin: vi.fn().mockResolvedValue(true),
      setupAutomaticSilentRefresh: vi.fn(),
      initLoginFlow: vi.fn(),
      logOut: vi.fn(),
      getAccessToken: vi.fn().mockReturnValue(null),
      hasValidAccessToken: vi.fn().mockReturnValue(false),
      getIdentityClaims: vi.fn().mockReturnValue({ name: 'MRA User' }),
    };
    TestBed.configureTestingModule({
      providers: [{ provide: OAuthService, useValue: oAuthService }],
    });
    authService = TestBed.inject(AuthService);
  });

  it('configures the OAuth client once', async () => {
    // given
    // when
    await authService.initialize();
    await authService.initialize();

    // then
    expect(oAuthService.configure).toHaveBeenCalledOnce();
    expect(oAuthService.configure).toHaveBeenCalledWith(authConfig);
    expect(oAuthService.loadDiscoveryDocumentAndTryLogin).toHaveBeenCalledOnce();
    expect(oAuthService.setupAutomaticSilentRefresh).toHaveBeenCalledOnce();
  });

  it('exposes the logged-in state after login', async () => {
    // given
    loginWithValidToken();

    // when
    await authService.initialize();

    // then
    expect(authService.isLoggedIn()).toBe(true);
    expect(authService.token()).toEqual(tokenPayload);
    expect(authService.userName()).toBe('MRA User');
  });

  it('follows OAuth events', async () => {
    // given
    await authService.initialize();
    loginWithValidToken();

    // when
    oAuthEventSubject.next({ type: 'token_received' } as OAuthEvent);

    // then
    expect(authService.isLoggedIn()).toBe(true);
  });

  it('restarts the login flow when the token refresh fails', async () => {
    // given
    await authService.initialize();

    // when
    oAuthEventSubject.next({ type: 'token_refresh_error' } as OAuthEvent);

    // then
    expect(oAuthService.initLoginFlow).toHaveBeenCalledOnce();
  });

  function loginWithValidToken(): void {
    oAuthService.getAccessToken.mockReturnValue(accessToken);
    oAuthService.hasValidAccessToken.mockReturnValue(true);
  }
});
