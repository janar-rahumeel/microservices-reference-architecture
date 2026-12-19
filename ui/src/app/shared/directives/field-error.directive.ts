import { computed, Directive, input, InputSignal, Signal } from '@angular/core';
import { FieldState, FieldTree, ValidationError } from '@angular/forms/signals';

@Directive({
  selector: '[mraFieldError]',
  host: {
    '[textContent]': 'message()',
  },
})
export class FieldErrorDirective {
  public readonly field: InputSignal<FieldTree<unknown>> = input.required({ alias: 'mraFieldError' });

  private readonly message: Signal<string> = computed((): string => {
    const state: FieldState<unknown> = this.field()();
    const error: ValidationError | undefined = state.errors()[0];
    if (!state.dirty() || !error) {
      return '';
    }

    return error.message ?? 'Invalid input';
  });
}
