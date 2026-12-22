import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting, TestRequest } from '@angular/common/http/testing';
import { OAuthService } from 'angular-oauth2-oidc';
import { authInterceptor } from './auth.interceptor';

describe('authInterceptor', () => {
  let accessToken: string;
  let httpClient: HttpClient;
  let httpTestingController: HttpTestingController;

  beforeEach(() => {
    accessToken = 'access-token';
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        { provide: OAuthService, useValue: { getAccessToken: (): string => accessToken } },
      ],
    });
    httpClient = TestBed.inject(HttpClient);
    httpTestingController = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTestingController.verify();
  });

  it('adds the bearer token and credentials to versioned API requests', () => {
    // given
    // when
    httpClient.get('https://api.mra.local:8443/api/v2/customers').subscribe();

    // then
    const testRequest: TestRequest = httpTestingController.expectOne('https://api.mra.local:8443/api/v2/customers');
    expect(testRequest.request.headers.get('Authorization')).toBe('Bearer access-token');
    expect(testRequest.request.withCredentials).toBe(true);
  });

  it('sends versioned API requests with credentials only when there is no token', () => {
    // given
    accessToken = '';

    // when
    httpClient.get('/api/v1').subscribe();

    // then
    const testRequest: TestRequest = httpTestingController.expectOne('/api/v1');
    expect(testRequest.request.headers.has('Authorization')).toBe(false);
    expect(testRequest.request.withCredentials).toBe(true);
  });

  it('sends issuer requests with credentials but without the bearer token', () => {
    // given
    // when
    httpClient.get('https://kc.mra.local:8443/realms/mra/.well-known/openid-configuration').subscribe();

    // then
    const testRequest: TestRequest = httpTestingController.expectOne(
      'https://kc.mra.local:8443/realms/mra/.well-known/openid-configuration',
    );
    expect(testRequest.request.headers.has('Authorization')).toBe(false);
    expect(testRequest.request.withCredentials).toBe(true);
  });

  it('leaves other requests untouched', () => {
    // given
    // when
    httpClient.get('/assets/i18n/en.json').subscribe();

    // then
    const testRequest: TestRequest = httpTestingController.expectOne('/assets/i18n/en.json');
    expect(testRequest.request.headers.has('Authorization')).toBe(false);
    expect(testRequest.request.withCredentials).toBe(false);
  });
});
