import { DestroyRef, Directive, inject, InjectionToken, signal, WritableSignal } from '@angular/core';
import { AbstractControl, FormGroup, ValidationErrors } from '@angular/forms';
import { Observable } from 'rxjs';
import { applyServerErrors, ServerErrorTarget } from './server-error.util';

export interface EditEntitySubFormHost<I> {

    registerSubForm(subForm: AbstractEditEntitySubForm<I>): void;

    unregisterSubForm(subForm: AbstractEditEntitySubForm<I>): void;

}

export const EDIT_ENTITY_SUB_FORM_HOST: InjectionToken<EditEntitySubFormHost<unknown>> = new InjectionToken<
    EditEntitySubFormHost<unknown>
>('EDIT_ENTITY_SUB_FORM_HOST');

@Directive()
export abstract class AbstractEditEntitySubForm<I> implements ServerErrorTarget {
    protected readonly generalErrorMessage: WritableSignal<string | null> = signal(null);

    protected abstract readonly form: FormGroup;

    protected constructor() {
        const host: EditEntitySubFormHost<I> = inject(EDIT_ENTITY_SUB_FORM_HOST) as EditEntitySubFormHost<I>;
        host.registerSubForm(this);
        inject(DestroyRef).onDestroy((): void => host.unregisterSubForm(this));
    }

    public abstract isChanged(): boolean;

    public abstract submit(parentId: I): Observable<unknown>;

    public validate(): boolean {
        this.generalErrorMessage.set(null);

        if (!this.isChanged() || this.form.valid) {
            return true;
        }

        Object.values(this.form.controls).forEach((control: AbstractControl): void => {
            if (control.invalid) {
                control.markAsDirty();
            }
        });

        return false;
    }

    public applyFieldErrors(validationErrors: ValidationErrors): void {
        const unmatchedMessages: string[] = applyServerErrors(this.form, validationErrors);
        if (unmatchedMessages.length > 0) {
            this.generalErrorMessage.set(unmatchedMessages.join('\n'));
        }
    }
}
