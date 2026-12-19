import { Service, inject } from '@angular/core';
import { MatDialog, MatDialogConfig, MatDialogRef } from '@angular/material/dialog';
import { ComponentType } from '@angular/cdk/overlay';
import { Observable } from 'rxjs';
import { OnSuccessfulSubmit } from '@shared/models/submit-result.model';
import { EditEntityComponent } from '@shared/edit-entity/abstract-edit-entity.form';
import { EditEntityDialogData, EditItemDialogComponent } from '@shared/edit-entity/edit-item-dialog/edit-item-dialog.component';
import { ConfirmationDialogComponent } from './confirmation-dialog/confirmation-dialog.component';

@Service()
export class DialogService {
  private readonly dialog: MatDialog = inject(MatDialog);

  public openCreateEntityDialog<E extends { id?: I }, I>(componentType: ComponentType<EditEntityComponent<E, I>>): MatDialogRef<object> {
    return this.openEntityDialog({ componentType });
  }

  public openEditEntityDialog<E extends { id?: I }, I>(
    componentType: ComponentType<EditEntityComponent<E, I>>,
    idOrEntity: I | E,
  ): MatDialogRef<object> {
    return this.openEntityDialog({ componentType, idOrEntity });
  }

  private openEntityDialog<E extends { id?: I }, I>(data: EditEntityDialogData<E, I>): MatDialogRef<object> {
    const dialogConfig: MatDialogConfig<EditEntityDialogData<E, I>> = new MatDialogConfig<EditEntityDialogData<E, I>>();
    dialogConfig.maxWidth = '100%';
    dialogConfig.autoFocus = true;
    dialogConfig.data = data;
    return this.dialog.open(EditItemDialogComponent<EditEntityDialogData<E, I>, E, I>, dialogConfig);
  }

  public openDeleteConfirmationDialog(action: Observable<OnSuccessfulSubmit>): MatDialogRef<ConfirmationDialogComponent> {
    const dialogConfig: MatDialogConfig = new MatDialogConfig();
    dialogConfig.width = '300px';
    dialogConfig.data = {
      title: 'Deleting ...',
      message: 'Are you sure?',
      actionButtonLabel: 'Yes',
      action: action,
    };
    return this.dialog.open(ConfirmationDialogComponent, dialogConfig);
  }
}
