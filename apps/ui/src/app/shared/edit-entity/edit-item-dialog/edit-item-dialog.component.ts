import {
  afterNextRender,
  AfterViewInit,
  Component,
  ComponentRef,
  computed,
  inject,
  Injector,
  Signal,
  signal,
  Type,
  viewChild,
  ViewContainerRef,
  WritableSignal,
} from '@angular/core';
import {
  MAT_DIALOG_DATA,
  MatDialogActions,
  MatDialogClose,
  MatDialogContent,
  MatDialogRef,
  MatDialogTitle,
} from '@angular/material/dialog';
import { MatButton } from '@angular/material/button';
import { MatError } from '@angular/material/form-field';
import { take } from 'rxjs';
import { NotificationService } from '@core/notification/notification.service';
import { OnSuccessfulSubmit } from '@shared/models/submit-result.model';
import { EditEntityComponent } from '../abstract-edit-entity.form';

@Component({
  selector: 'mra-edit-item-dialog',
  templateUrl: './edit-item-dialog.component.html',
  imports: [MatButton, MatDialogActions, MatDialogClose, MatDialogContent, MatDialogTitle, MatError],
})
export class EditItemDialogComponent<D extends EditEntityDialogData<E, I>, E extends { id?: I }, I> implements AfterViewInit {
  private readonly title: Signal<string> = computed((): string => this.hosted()?.instance.formTitle() ?? '');
  private readonly generalErrorMessage: Signal<string | null> = computed(
    (): string | null => this.hosted()?.instance.generalErrorMessage() ?? null,
  );

  private readonly contentViewContainerReference: Signal<ViewContainerRef> = viewChild.required('content', { read: ViewContainerRef });
  private readonly data: D = inject<D>(MAT_DIALOG_DATA);
  private readonly notificationService: NotificationService = inject(NotificationService);
  private readonly injector: Injector = inject(Injector);
  private readonly matDialogReference: MatDialogRef<EditItemDialogComponent<EditEntityDialogData<E, I>, E, I>> =
    inject<MatDialogRef<EditItemDialogComponent<EditEntityDialogData<E, I>, E, I>>>(MatDialogRef);
  private readonly hosted: WritableSignal<ComponentRef<EditEntityComponent<E, I>> | undefined> = signal(undefined);

  public ngAfterViewInit(): void {
    const componentReference: ComponentRef<EditEntityComponent<E, I>> = this.contentViewContainerReference().createComponent(
      this.data.componentType,
    );

    if (this.data.idOrEntity) {
      componentReference.instance.set(this.data.idOrEntity);
    }

    this.matDialogReference.updateSize(componentReference.instance.getDisplayWidth() + 48 + 'px');

    afterNextRender(
      (): void => {
        this.hosted.set(componentReference);
      },
      { injector: this.injector },
    );
  }

  private onSaveClicked(): void {
    const hosted: EditEntityComponent<E, I> | undefined = this.hosted()?.instance;
    hosted
      ?.onSubmitButtonClicked()
      .pipe(take(1))
      .subscribe((onSuccessfulSubmit: OnSuccessfulSubmit): void => {
        this.notificationService.onSuccess(onSuccessfulSubmit.feedbackMessage);
        if (onSuccessfulSubmit.closeContainer) {
          setTimeout((): void => {
            this.matDialogReference.close();
          }, 1000);
        }
      });
  }
}

export interface EditEntityDialogData<E extends { id?: I }, I> {
  componentType: Type<EditEntityComponent<E, I>>;

  idOrEntity?: I | E;
}
