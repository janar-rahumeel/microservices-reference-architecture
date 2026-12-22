import { inject, Service, Injector } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { Observable, Subject } from 'rxjs';
import { ApiError, FieldErrorMessages } from '@core/models/api-error.model';
import { TranslateService } from '@ngx-translate/core';

@Service()
export class ErrorService {
  private readonly globalErrorsSubject: Subject<ApiError> = new Subject<ApiError>();
  private readonly entityFieldValidationErrorsSubject: Subject<FieldErrorMessages> = new Subject<FieldErrorMessages>();

  public readonly globalErrors$: Observable<ApiError> = this.globalErrorsSubject.asObservable();
  public readonly entityFieldValidationErrors$: Observable<FieldErrorMessages> = this.entityFieldValidationErrorsSubject.asObservable();

  // Resolved lazily: TranslateService -> HttpClient -> errorInterceptor -> ErrorService would otherwise be circular.
  private readonly injector: Injector = inject(Injector);

  public handleHttpErrorResponse(httpErrorResponse: HttpErrorResponse): void {
    if (httpErrorResponse.error instanceof ErrorEvent) {
      const apiError: ApiError = this.buildError('CLIENT', httpErrorResponse.error.message);
      this.push(apiError);
      return;
    }

    switch (httpErrorResponse.status) {
      case 0: {
        const apiError: ApiError = this.buildError('NETWORK', 'Connection error');
        this.push(apiError);
        break;
      }
      case 422:
        this.entityFieldValidationErrorsSubject.next(this.toFieldErrorMessages(httpErrorResponse));
        break;
      default: {
        const apiError: ApiError | undefined = httpErrorResponse.error as ApiError | undefined;
        this.push(apiError?.errorCode ? apiError : this.buildError('EXCEPTION', 'Unknown error'));
      }
    }
  }

  private buildError(errorCode: string, message: string): ApiError {
    return { errorCode: errorCode, message: message };
  }

  private push(apiError: ApiError): void {
    console.error(`${new Date().toISOString()} [ERROR_ID:${apiError.id ?? 'UNKNOWN'}] ${apiError.message ?? 'Unknown error'}`);
    this.globalErrorsSubject.next(apiError);
  }

  public toFieldErrorMessages(httpErrorResponse: HttpErrorResponse): FieldErrorMessages {
    const apiError: ApiError | undefined = httpErrorResponse.error as ApiError | undefined;
    const fieldErrorMessages: FieldErrorMessages = {};
    for (const fieldError of apiError?.fieldErrors ?? []) {
      fieldErrorMessages[fieldError.field] = this.translateErrorCode(fieldError.code, fieldError.parameters);
    }
    if (Object.keys(fieldErrorMessages).length === 0) {
      fieldErrorMessages['general'] = this.translateErrorCode(
        apiError?.errorCode ?? '',
        undefined,
        apiError?.message ?? 'Unprocessable request',
      );
    }
    return fieldErrorMessages;
  }

  private translateErrorCode(code: string, parameters?: Record<string, unknown>, fallback?: string): string {
    if (!code) {
      return fallback ?? code;
    }
    const translated: string = this.injector.get(TranslateService).instant(code, parameters) as string;
    return translated === code ? (fallback ?? code) : translated;
  }
}
