import { FormGroup, ValidationErrors } from '@angular/forms';

export interface ServerErrorTarget {

  applyFieldErrors(validationErrors: ValidationErrors): void;

}

export function applyServerErrors(form: FormGroup, validationErrors: ValidationErrors, onlySelf = false): string[] {
  const unmatchedMessages: string[] = [];
  Object.entries(validationErrors).forEach(([fieldName, errorMessage]: [string, unknown]): void => {
    const control = form.get(fieldName);
    if (control) {
      control.markAsDirty({ onlySelf });
      control.setErrors({ server: errorMessage });
    } else {
      unmatchedMessages.push(String(errorMessage));
    }
  });
  return unmatchedMessages;
}
