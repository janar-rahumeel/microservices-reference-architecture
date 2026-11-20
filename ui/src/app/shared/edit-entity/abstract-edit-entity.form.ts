import { AbstractControl, FormGroup, ValidationErrors } from '@angular/forms';
import { concat, defer, finalize, Observable, Subject, switchMap, take, tap, toArray } from 'rxjs';
import { DestroyRef, Directive, effect, inject, OnInit, Signal, signal, WritableSignal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { EntityService } from '@shared/data-access/entity-service.model';
import { OnSuccessfulSubmit } from '@shared/models/submit-result.model';
import { ErrorService } from '@core/error/error.service';
import { AbstractEditEntitySubForm, EditEntitySubFormHost } from '@shared/edit-entity/abstract-edit-entity-sub-form';
import { applyServerErrors, ServerErrorTarget } from '@shared/edit-entity/server-error.util';

@Directive()
export abstract class AbstractEditEntityForm<
  S extends EntityService<E, I>,
  E extends {
    id?: I;
  },
  I,
> implements OnInit, EditEntityComponent<E, I>, EditEntitySubFormHost<I>, ServerErrorTarget
{
  protected abstract readonly entityForm: Signal<FormGroup>;
  protected readonly errorService: ErrorService = inject(ErrorService);
  protected readonly onSuccessfulSubmitSubject: Subject<OnSuccessfulSubmit> = new Subject<OnSuccessfulSubmit>();
  protected readonly generalErrorMessageSignal: WritableSignal<string | null> = signal(null);
  protected entity: WritableSignal<E | undefined> = signal(undefined);

  public readonly generalErrorMessage: Signal<string | null> = this.generalErrorMessageSignal.asReadonly();

  private readonly destroyReference: DestroyRef = inject(DestroyRef);
  private readonly subForms: AbstractEditEntitySubForm<I>[] = [];
  private entityCallback: (entity: E) => void = (): void => undefined;
  private id?: I;
  private submitting = false;
  private activeSubForm?: AbstractEditEntitySubForm<I>;

  protected constructor(protected readonly entityService: S) {
    effect((): void => {
      const entity: E | undefined = this.entity();
      if (entity) {
        this.entityForm().patchValue(entity);
        this.entityCallback(entity);
      }
    });
  }

  protected abstract onInit(): void;

  protected abstract getTitle(): string;

  public ngOnInit(): void {
    this.subscribe(this.errorService.entityFieldValidationErrors$, (validationErrors: ValidationErrors): void => {
      if (this.submitting) {
        const target: ServerErrorTarget = this.activeSubForm ?? this;
        target.applyFieldErrors(validationErrors);
      }
    });
    this.onInit();
  }

  public applyFieldErrors(validationErrors: ValidationErrors): void {
    applyServerErrors(this.entityForm(), validationErrors, true).forEach((message: string): void =>
      this.generalErrorMessageSignal.set(message),
    );
  }

  public set(idOrEntity: I | E): void {
    if (typeof idOrEntity === 'object' && idOrEntity !== null) {
      const entity: E = idOrEntity as E;
      this.id = entity.id;
      this.entity.set(entity);
      return;
    }

    const id: I = idOrEntity as I;
    this.id = id;
    if (this.entityService.get) {
      this.subscribeOnce(this.entityService.get(id), (entity: E): void => this.entity.set(entity));
    }
  }

  public getFormTitle(): string {
    if (this.id) {
      return this.getTitle() + ' (Edit)';
    }
    return this.getTitle() + ' (New)';
  }

  public getDisplayWidth(): number {
    return 400; // Default
  }

  public onSubmitButtonClicked(): Subject<OnSuccessfulSubmit> {
    this.generalErrorMessageSignal.set(null);

    const form: FormGroup = this.entityForm();
    const subFormsValid: boolean = this.subForms.map((subForm: AbstractEditEntitySubForm<I>): boolean => subForm.validate()).every(Boolean);

    if (form.valid && subFormsValid && !this.submitting) {
      this.save(this.getFormEntity());
    }

    if (form.invalid) {
      Object.values(form.controls).forEach((control: AbstractControl): void => {
        if (control.invalid) {
          control.markAsDirty({ onlySelf: true });
          control.updateValueAndValidity({ onlySelf: true });
        }
      });
    }

    return this.onSuccessfulSubmitSubject;
  }

  public registerSubForm(subForm: AbstractEditEntitySubForm<I>): void {
    this.subForms.push(subForm);
  }

  public unregisterSubForm(subForm: AbstractEditEntitySubForm<I>): void {
    const index: number = this.subForms.indexOf(subForm);
    if (index >= 0) {
      this.subForms.splice(index, 1);
    }
  }

  protected getFormEntity(): E {
    return { ...(this.entityForm().getRawValue() as E), id: this.id };
  }

  protected isContainerClosedAfterInsert(): boolean {
    return true;
  }

  private save(entity: E): void {
    const creating: boolean = entity.id === undefined;
    const savedEntity: Observable<E> = creating ? this.entityService.insert(entity) : this.entityService.update(entity);

    this.submitting = true;
    savedEntity
      .pipe(
        take(1),
        tap((saved: E): void => {
          this.id = saved.id;
          this.entity.set(saved);
        }),
        switchMap((saved: E): Observable<unknown> => this.saveSubForms(saved.id as I)),
        finalize((): void => {
          this.activeSubForm = undefined;
          this.submitting = false;
        }),
      )
      .subscribe({
        next: (): void =>
          this.onSuccessfulSubmitSubject.next({
            feedbackMessage: creating ? 'Created' : 'Updated',
            closeContainer: creating && this.isContainerClosedAfterInsert(),
          }),
        error: (): void => undefined,
      });
  }

  private saveSubForms(parentId: I): Observable<unknown> {
    const changedSubForms: AbstractEditEntitySubForm<I>[] = this.subForms.filter((subForm: AbstractEditEntitySubForm<I>): boolean =>
      subForm.isChanged(),
    );
    return concat(
      ...changedSubForms.map(
        (subForm: AbstractEditEntitySubForm<I>): Observable<unknown> =>
          defer((): Observable<unknown> => {
            this.activeSubForm = subForm;
            return subForm.submit(parentId).pipe(take(1));
          }),
      ),
    ).pipe(toArray());
  }

  protected onEntity(entityCallback: (entity: E) => void = (): void => undefined): void {
    this.onEntityOrElse(entityCallback);
  }

  protected onEntityOrElse(
    entityCallback: (entity: E) => void = (): void => undefined,
    elseCallback: () => void = (): void => undefined,
  ): void {
    if (this.id) {
      this.entityCallback = entityCallback;
    } else {
      elseCallback();
    }
  }

  protected subscribe<T>(observable: Observable<T>, callback: (object: T) => void): void {
    observable.pipe(takeUntilDestroyed(this.destroyReference)).subscribe(callback);
  }

  protected subscribeOnce<T>(observable: Observable<T>, callback: (object: T) => void): void {
    observable.pipe(take(1)).subscribe(callback);
  }
}

export interface EditEntityComponent<E extends { id?: I }, I> {
  readonly generalErrorMessage: Signal<string | null>;

  set(idOrEntity: I | E): void;

  getFormTitle(): string;

  getDisplayWidth(): number;

  onSubmitButtonClicked(): Observable<OnSuccessfulSubmit>;
}
