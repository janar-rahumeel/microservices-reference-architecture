import { HttpErrorResponse } from '@angular/common/http';
import { WritableSignal } from '@angular/core';
import { FieldState, FieldTree, submit, TreeValidationResult, ValidationError } from '@angular/forms/signals';
import { ErrorService } from '@core/error/error.service';
import { FieldErrorMessages } from '@core/models/api-error.model';

export function validateForm<M extends object>(form: FieldTree<M>): boolean {
  if (form().valid()) {
    return true;
  }

  markInvalidFieldsAsDirty(form);
  return false;
}

export async function submitToServer<M extends object>(
  form: FieldTree<M>,
  request: () => Promise<unknown>,
  errorService: ErrorService,
  generalErrorMessage: WritableSignal<string | null>,
): Promise<boolean> {
  let rejected: boolean = false;
  try {
    await submit(form, async (): Promise<TreeValidationResult> => {
      try {
        await request();
        return undefined;
      } catch (error: unknown) {
        rejected = true;
        if (error instanceof HttpErrorResponse && error.status === 422) {
          return toServerErrors(form, errorService.toFieldErrorMessages(error), generalErrorMessage);
        }
        return undefined;
      }
    });
    return !rejected;
  } finally {
    markInvalidFieldsAsDirty(form);
  }
}

function toServerErrors<M extends object>(
  form: FieldTree<M>,
  fieldErrorMessages: FieldErrorMessages,
  generalErrorMessage: WritableSignal<string | null>,
): ValidationError.WithFieldTree[] {
  const fields: Map<string, FieldTree<unknown>> = new Map(fieldsOf(form));
  const fieldErrors: ValidationError.WithFieldTree[] = [];
  const unmatchedMessages: string[] = [];
  Object.entries(fieldErrorMessages).forEach(([fieldName, message]: [string, string]): void => {
    const fieldTree: FieldTree<unknown> | undefined = fields.get(fieldName);
    if (fieldTree) {
      fieldErrors.push({ kind: 'server', message, fieldTree });
    } else {
      unmatchedMessages.push(message);
    }
  });
  if (unmatchedMessages.length > 0) {
    generalErrorMessage.set(unmatchedMessages.join('\n'));
  }
  return fieldErrors;
}

function markInvalidFieldsAsDirty<M extends object>(form: FieldTree<M>): void {
  for (const [, field] of fieldsOf(form)) {
    const state: FieldState<unknown> = field();
    if (state.invalid()) {
      state.markAsDirty();
    }
  }
}

function fieldsOf<M extends object>(form: FieldTree<M>): [string, FieldTree<unknown>][] {
  return [...(form as unknown as Iterable<[string, FieldTree<unknown>]>)];
}
