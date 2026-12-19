import { FieldTree } from '@angular/forms/signals';
import { firstValueFrom, Observable, Subject, take } from 'rxjs';
import { computed, Directive, effect, inject, Signal, signal, viewChildren, WritableSignal } from '@angular/core';
import { EntityService } from '@shared/data-access/entity-service.model';
import { OnSuccessfulSubmit } from '@shared/models/submit-result.model';
import { ErrorService } from '@core/error/error.service';
import { EDIT_ENTITY_SUB_FORM, EditEntitySubForm } from '@shared/edit-entity/abstract-edit-entity-sub-form';
import { submitToServer, validateForm } from '@shared/edit-entity/form-submission.util';

@Directive()
export abstract class AbstractEditEntityForm<
  S extends EntityService<E, I>,
  E extends {
    id?: I;
  },
  I,
  M extends object,
> implements EditEntityComponent<E, I>
{
  public readonly generalErrorMessage: Signal<string | null> = computed((): string | null => this.generalErrorMessageSignal());
  public readonly formTitle: Signal<string> = computed((): string => `${this.getTitle()} (${this.id() === undefined ? 'New' : 'Edit'})`);

  protected abstract readonly entityForm: FieldTree<M>;
  protected readonly formModel: WritableSignal<M>;
  protected readonly entity: WritableSignal<E | undefined> = signal(undefined);

  private readonly errorService: ErrorService = inject(ErrorService);
  private readonly onSuccessfulSubmitSubject: Subject<OnSuccessfulSubmit> = new Subject<OnSuccessfulSubmit>();
  private readonly generalErrorMessageSignal: WritableSignal<string | null> = signal(null);
  private readonly subForms: Signal<readonly EditEntitySubForm<I>[]> = viewChildren<EditEntitySubForm<I>>(EDIT_ENTITY_SUB_FORM);
  private readonly id: WritableSignal<I | undefined> = signal(undefined);
  private submitting: boolean = false;

  protected constructor(
    protected readonly entityService: S,
    emptyFormModel: M,
  ) {
    this.formModel = signal(emptyFormModel);
    effect((): void => {
      const entity: E | undefined = this.entity();
      if (entity) {
        this.formModel.set(this.toFormModel(entity));
        this.entityForm().reset();
      }
    });
  }

  protected abstract toFormModel(entity: E): M;

  protected abstract getTitle(): string;

  public set(idOrEntity: I | E): void {
    if (typeof idOrEntity === 'object' && idOrEntity !== null) {
      const entity: E = idOrEntity as E;
      this.id.set(entity.id);
      this.entity.set(entity);
      return;
    }

    const id: I = idOrEntity as I;
    this.id.set(id);
    if (this.entityService.get) {
      this.entityService
        .get(id)
        .pipe(take(1))
        .subscribe((entity: E): void => this.entity.set(entity));
    }
  }

  public getDisplayWidth(): number {
    return 400; // Default
  }

  public onSubmitButtonClicked(): Subject<OnSuccessfulSubmit> {
    this.generalErrorMessageSignal.set(null);
    const formValid: boolean = validateForm(this.entityForm);
    const subFormsValid: boolean = this.subForms()
      .map((subForm: EditEntitySubForm<I>): boolean => subForm.validate())
      .every(Boolean);

    if (formValid && subFormsValid && !this.submitting) {
      void this.save({ ...this.toEntity(this.formModel()), id: this.id() });
    }

    return this.onSuccessfulSubmitSubject;
  }

  protected abstract toEntity(formModel: M): E;

  private async save(entity: E): Promise<void> {
    const creating: boolean = entity.id === undefined;
    const savedEntity: Observable<E> = creating ? this.entityService.insert(entity) : this.entityService.update(entity);

    this.submitting = true;
    try {
      const entitySaved: boolean = await submitToServer(
        this.entityForm,
        async (): Promise<void> => {
          const saved: E = await firstValueFrom(savedEntity);
          this.id.set(saved.id);
          this.entity.set(saved);
        },
        this.errorService,
        this.generalErrorMessageSignal,
      );
      if (entitySaved && (await this.saveSubForms(this.id() as I))) {
        this.onSuccessfulSubmitSubject.next({
          feedbackMessage: creating ? 'Created' : 'Updated',
          closeContainer: creating && this.isContainerClosedAfterInsert(),
        });
      }
    } finally {
      this.submitting = false;
    }
  }

  private async saveSubForms(parentId: I): Promise<boolean> {
    for (const subForm of this.subForms().filter((subForm: EditEntitySubForm<I>): boolean => subForm.isChanged())) {
      if (!(await subForm.submit(parentId))) {
        return false;
      }
    }
    return true;
  }

  protected isContainerClosedAfterInsert(): boolean {
    return true;
  }
}

export interface EditEntityComponent<E extends { id?: I }, I> {
  readonly generalErrorMessage: Signal<string | null>;
  readonly formTitle: Signal<string>;

  set(idOrEntity: I | E): void;

  getDisplayWidth(): number;

  onSubmitButtonClicked(): Observable<OnSuccessfulSubmit>;
}
