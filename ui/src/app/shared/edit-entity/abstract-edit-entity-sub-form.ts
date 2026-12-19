import { Directive, inject, InjectionToken, signal, WritableSignal } from '@angular/core';
import { FieldTree } from '@angular/forms/signals';
import { ErrorService } from '@core/error/error.service';
import { submitToServer, validateForm } from './form-submission.util';

export interface EditEntitySubForm<I> {

    isChanged(): boolean;

    validate(): boolean;

    submit(parentId: I): Promise<boolean>;

}

export const EDIT_ENTITY_SUB_FORM: InjectionToken<EditEntitySubForm<unknown>> = new InjectionToken<EditEntitySubForm<unknown>>(
    'EDIT_ENTITY_SUB_FORM',
);

@Directive()
export abstract class AbstractEditEntitySubForm<I, M extends object> implements EditEntitySubForm<I> {
    protected abstract readonly form: FieldTree<M>;
    protected readonly generalErrorMessage: WritableSignal<string | null> = signal(null);

    private readonly errorService: ErrorService = inject(ErrorService);

    public abstract isChanged(): boolean;

    public abstract submit(parentId: I): Promise<boolean>;

    public validate(): boolean {
        this.generalErrorMessage.set(null);
        return !this.isChanged() || validateForm(this.form);
    }

    protected submitToServer(request: () => Promise<unknown>): Promise<boolean> {
        return submitToServer(this.form, request, this.errorService, this.generalErrorMessage);
    }
}
