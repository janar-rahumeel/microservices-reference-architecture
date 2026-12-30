import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { TranslateService } from '@ngx-translate/core';
import { ApiError, FieldErrorMessages } from '@core/models/api-error.model';
import { ErrorService } from './error.service';

describe('ErrorService', () => {
  const translations: Record<string, string> = { 'customer.code.duplicate': 'Code {{code}} is taken' };

  let errorService: ErrorService;
  let apiErrors: ApiError[];
  let fieldErrorMessagesList: FieldErrorMessages[];

  beforeEach(() => {
    vi.spyOn(console, 'error').mockImplementation((): void => undefined);
    TestBed.configureTestingModule({
      providers: [
        {
          provide: TranslateService,
          useValue: {
            instant: (key: string, parameters?: Record<string, unknown>): string =>
              translations[key]?.replace('{{code}}', String(parameters?.['code'])) ?? key,
          },
        },
      ],
    });
    errorService = TestBed.inject(ErrorService);
    apiErrors = [];
    fieldErrorMessagesList = [];
    errorService.globalErrors$.subscribe((apiError: ApiError): number => apiErrors.push(apiError));
    errorService.entityFieldValidationErrors$.subscribe((fieldErrorMessages: FieldErrorMessages): number =>
      fieldErrorMessagesList.push(fieldErrorMessages),
    );
  });

  it('publishes network errors', () => {
    // given
    // when
    errorService.handleHttpErrorResponse(new HttpErrorResponse({ status: 0 }));

    // then
    expect(apiErrors).toEqual([{ errorCode: 'NETWORK', message: 'Connection error' }]);
  });

  it('publishes the server error as is', () => {
    // given
    const apiError: ApiError = { id: 'error-1', errorCode: 'CONFLICT', message: 'Conflict' };

    // when
    errorService.handleHttpErrorResponse(new HttpErrorResponse({ status: 409, error: apiError }));

    // then
    expect(apiErrors).toEqual([apiError]);
  });

  it('publishes an unknown error when the server sends no error code', () => {
    // given
    // when
    errorService.handleHttpErrorResponse(new HttpErrorResponse({ status: 500, error: 'Internal Server Error' }));

    // then
    expect(apiErrors).toEqual([{ errorCode: 'EXCEPTION', message: 'Unknown error' }]);
  });

  it('publishes validation errors as translated field messages', () => {
    // given
    const apiError: ApiError = {
      errorCode: 'VALIDATION',
      fieldErrors: [
        { field: 'code', code: 'customer.code.duplicate', parameters: { code: 'C1' } },
        { field: 'name', code: 'NotBlank' },
      ],
    };

    // when
    errorService.handleHttpErrorResponse(new HttpErrorResponse({ status: 422, error: apiError }));

    // then
    expect(apiErrors).toEqual([]);
    expect(fieldErrorMessagesList).toEqual([{ code: 'Code C1 is taken', name: 'NotBlank' }]);
  });

  it('falls back to a general message when a validation error has no field errors', () => {
    // given
    // when
    const fieldErrorMessages: FieldErrorMessages = errorService.toFieldErrorMessages(
      new HttpErrorResponse({ status: 422, error: { errorCode: 'customer.locked', message: 'Customer is locked' } }),
    );

    // then
    expect(fieldErrorMessages).toEqual({ general: 'Customer is locked' });
  });
});
