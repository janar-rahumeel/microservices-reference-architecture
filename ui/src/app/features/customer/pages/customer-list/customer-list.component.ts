import { Component, inject, Signal, viewChild } from '@angular/core';
import { MatInput, MatInputModule } from '@angular/material/input';
import { map, Observable } from 'rxjs';
import { MatToolbarModule } from '@angular/material/toolbar';
import { MatIconModule } from '@angular/material/icon';
import { MatButtonModule } from '@angular/material/button';
import { MatTooltipModule } from '@angular/material/tooltip';
import { MatTableModule } from '@angular/material/table';
import { MatSortModule } from '@angular/material/sort';
import { MatPaginatorModule } from '@angular/material/paginator';
import { MatDialogRef } from '@angular/material/dialog';
import { AbstractSimpleListDirective } from '@shared/list/abstract-simple-list.directive';
import { ListDataSource } from '@shared/data-access/list.data-source';
import { DialogService } from '@shared/dialog/dialog.service';
import { OnSuccessfulSubmit } from '@shared/models/submit-result.model';
import { CustomerService } from '../../data-access/customer.service';
import { CustomerFilter, CustomerListElement } from '../../models/customer.model';
import { CustomerFormComponent } from '../../components/customer-form/customer-form.component';

@Component({
  selector: 'mra-customer-list',
  templateUrl: './customer-list.component.html',
  styleUrl: './customer-list.component.scss',
  imports: [
    MatButtonModule,
    MatIconModule,
    MatInputModule,
    MatPaginatorModule,
    MatSortModule,
    MatTableModule,
    MatToolbarModule,
    MatTooltipModule,
  ],
  providers: [CustomerService],
})
export class CustomerListComponent extends AbstractSimpleListDirective<CustomerService, CustomerFilter, CustomerListElement> {
  private readonly customerService: CustomerService = inject(CustomerService);
  private readonly dialogService: DialogService = inject(DialogService);
  private readonly partialNameMatInput: Signal<MatInput> = viewChild.required('partialNameMatInput', { read: MatInput });
  private readonly partialCodeMatInput: Signal<MatInput> = viewChild.required('partialCodeMatInput', { read: MatInput });

  public constructor() {
    super(new ListDataSource(inject(CustomerService)), ['type', 'name', 'code', 'actions']);
  }

  public override getListTitle(): string {
    return 'Customers';
  }

  protected override onAfterViewInit(): void {
    this.onSearchButtonClicked();
  }

  private onSearchButtonClicked(): void {
    this.setFilter({
      partialName: this.partialNameMatInput().value,
      partialCode: this.partialCodeMatInput().value,
    });
  }

  private onCreateButtonClicked(): void {
    this.reloadListAfterClosed(this.dialogService.openCreateEntityDialog(CustomerFormComponent));
  }

  private onEditButtonClicked(customerListElement: CustomerListElement): void {
    this.reloadListAfterClosed(this.dialogService.openEditEntityDialog(CustomerFormComponent, customerListElement.id));
  }

  private onDeleteButtonClicked(customerListElement: CustomerListElement): void {
    const action: Observable<OnSuccessfulSubmit> = this.customerService
      .delete(customerListElement)
      .pipe(map((): OnSuccessfulSubmit => ({ feedbackMessage: 'Deleted', closeContainer: true })));
    this.reloadListAfterClosed(this.dialogService.openDeleteConfirmationDialog(action));
  }

  private reloadListAfterClosed(dialogReference: MatDialogRef<unknown>): void {
    dialogReference.afterClosed().subscribe((): void => this.loadList());
  }
}
