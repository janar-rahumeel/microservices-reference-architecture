import {computed, inject, Service, Signal, signal, WritableSignal} from '@angular/core';
import {filter} from 'rxjs';
import {OAuthEvent, OAuthService} from 'angular-oauth2-oidc';
import {authConfig} from '@core/auth/auth.config';

@Service()
export class AuthService {
    public readonly isLoggedIn: Signal<boolean> = computed((): boolean => this.loggedIn());
    public readonly token: Signal<unknown> = computed((): unknown => {
        const accessToken: string | null = this.accessToken();
        return accessToken ? JSON.parse(atob(accessToken.split('.')[1])) : null;
    });
    public readonly userName: Signal<string> = computed((): string =>
        this.loggedIn() ? this.oAuthService.getIdentityClaims()['name'] as string : '',
    );

    private readonly oAuthService: OAuthService = inject(OAuthService);
    private readonly accessToken: WritableSignal<string | null> = signal(null);
    private readonly loggedIn: WritableSignal<boolean> = signal(false);
    private initialized: boolean = false;

    public async initialize(): Promise<void> {
        if (this.initialized) {
            return;
        }

        this.oAuthService.configure(authConfig);
        await this.oAuthService.loadDiscoveryDocumentAndTryLogin();
        this.oAuthService.setupAutomaticSilentRefresh();
        this.oAuthService.events.pipe(filter((event: OAuthEvent): boolean => event.type === 'token_refresh_error')).subscribe((): void => {
            this.oAuthService.initLoginFlow();
        });
        this.oAuthService.events.subscribe((): void => this.refreshState());
        this.refreshState();
        this.initialized = true;
    }

    private refreshState(): void {
        this.accessToken.set(this.oAuthService.getAccessToken() || null);
        this.loggedIn.set(this.oAuthService.hasValidAccessToken());
    }

    public login(): void {
        this.oAuthService.initLoginFlow();
    }

    public logout(): void {
        this.oAuthService.logOut();
    }
}
