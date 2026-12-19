import { Component, computed, inject, ResourceRef, Signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { Observable } from 'rxjs';
import { applyWhen, disabled, FieldTree, form, FormField, FormRoot, pattern, required, SchemaPathTree } from '@angular/forms/signals';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { AbstractEditEntityForm } from '@shared/edit-entity/abstract-edit-entity.form';
import { FieldErrorDirective } from '@shared/directives/field-error.directive';
import { CustomerService } from '../../data-access/customer.service';
import { CustomerAddressFormComponent } from '../customer-address-form/customer-address-form.component';
import { AddressType, Customer, CustomerAddress, CustomerType } from '../../models/customer.model';

interface CustomerFormModel {
    type: CustomerType;
    firstName: string;
    lastName: string;
    personalIdentificationCode: string;
    name: string;
    registrationCode: string;
}

@Component({
    selector: 'mra-customer-form',
    templateUrl: './customer-form.component.html',
    styleUrl: './customer-form.component.scss',
    imports: [
        CustomerAddressFormComponent,
        FieldErrorDirective,
        FormField,
        FormRoot,
        MatFormFieldModule,
        MatInputModule,
        MatSelectModule,
    ],
    providers: [CustomerService],
})
export class CustomerFormComponent extends AbstractEditEntityForm<CustomerService, Customer, string, CustomerFormModel> {
    private static readonly EMPTY_FORM_MODEL: CustomerFormModel = {
        type: CustomerType.Person,
        firstName: '',
        lastName: '',
        personalIdentificationCode: '',
        name: '',
        registrationCode: '',
    };

    protected readonly entityForm: FieldTree<CustomerFormModel> = form(this.formModel, (path: SchemaPathTree<CustomerFormModel>): void => {
        required(path.type, { message: 'Required' });
        disabled(path.type, (): boolean => this.entity()?.id !== undefined);
        applyWhen(
            path,
            ({ value }): boolean => value().type === CustomerType.Person,
            (personPath: SchemaPathTree<CustomerFormModel>): void => {
                required(personPath.firstName, { message: 'Required' });
                required(personPath.lastName, { message: 'Required' });
                required(personPath.personalIdentificationCode, { message: 'Required' });
                pattern(personPath.personalIdentificationCode, /^\d{11}$/, { message: 'Must be 11 digits' });
            },
        );
        applyWhen(
            path,
            ({ value }): boolean => value().type === CustomerType.LegalEntity,
            (legalEntityPath: SchemaPathTree<CustomerFormModel>): void => {
                required(legalEntityPath.name, { message: 'Required' });
                required(legalEntityPath.registrationCode, { message: 'Required' });
            },
        );
    });

    private readonly types: CustomerType[] = [CustomerType.Person, CustomerType.LegalEntity];
    private readonly isPersonFieldsVisible: Signal<boolean> = computed(
        (): boolean => this.entityForm.type().value() === CustomerType.Person,
    );
    private readonly AddressType: typeof AddressType = AddressType;
    private readonly contactAddress: Signal<CustomerAddress | undefined> = computed((): CustomerAddress | undefined =>
        this.addressList().find((address: CustomerAddress): boolean => address.type === AddressType.Contact),
    );
    private readonly billingAddress: Signal<CustomerAddress | undefined> = computed((): CustomerAddress | undefined =>
        this.addressList().find((address: CustomerAddress): boolean => address.type === AddressType.Billing),
    );
    private readonly addresses: ResourceRef<CustomerAddress[]> = rxResource({
        params: (): string | undefined => this.entity()?.id,
        stream: ({ params: customerId }: { params: string }): Observable<CustomerAddress[]> => this.entityService.getAddresses(customerId),
        defaultValue: [],
    });
    private readonly addressList: Signal<CustomerAddress[]> = computed((): CustomerAddress[] =>
        this.addresses.hasValue() ? this.addresses.value() : [],
    );

    public constructor() {
        super(inject(CustomerService), CustomerFormComponent.EMPTY_FORM_MODEL);
    }

    public override getDisplayWidth(): number {
        return 440;
    }

    protected override isContainerClosedAfterInsert(): boolean {
        return false;
    }

    protected override getTitle(): string {
        return 'Customer';
    }

    protected override toFormModel(customer: Customer): CustomerFormModel {
        return customer.type === CustomerType.Person
            ? {
                  ...CustomerFormComponent.EMPTY_FORM_MODEL,
                  type: customer.type,
                  firstName: customer.firstName,
                  lastName: customer.lastName,
                  personalIdentificationCode: customer.personalIdentificationCode,
              }
            : {
                  ...CustomerFormComponent.EMPTY_FORM_MODEL,
                  type: customer.type,
                  name: customer.name,
                  registrationCode: customer.registrationCode,
              };
    }

    protected override toEntity(formModel: CustomerFormModel): Customer {
        return (
            formModel.type === CustomerType.Person
                ? {
                      type: formModel.type,
                      firstName: formModel.firstName,
                      lastName: formModel.lastName,
                      personalIdentificationCode: formModel.personalIdentificationCode,
                  }
                : {
                      type: formModel.type,
                      name: formModel.name,
                      registrationCode: formModel.registrationCode,
                  }
        ) as Customer;
    }
}
