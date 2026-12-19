import {
    Component,
    computed,
    effect,
    forwardRef,
    inject,
    input,
    InputSignal,
    linkedSignal,
    Signal,
    signal,
    WritableSignal,
} from '@angular/core';
import { FieldTree, form, FormField, maxLength, pattern, required, SchemaPathTree } from '@angular/forms/signals';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatTooltipModule } from '@angular/material/tooltip';
import { firstValueFrom, map, Observable, take, tap } from 'rxjs';
import { DialogService } from '@shared/dialog/dialog.service';
import { AbstractEditEntitySubForm, EDIT_ENTITY_SUB_FORM } from '@shared/edit-entity/abstract-edit-entity-sub-form';
import { FieldErrorDirective } from '@shared/directives/field-error.directive';
import { OnSuccessfulSubmit } from '@shared/models/submit-result.model';
import { CustomerService } from '../../data-access/customer.service';
import { AddressType, CustomerAddress, CustomerAddressDetails } from '../../models/customer.model';

interface AddressFormModel {
    countryCode: string;
    administrativeArea: string;
    locality: string;
    addressLine1: string;
    addressLine2: string;
    postalCode: string;
}

@Component({
    selector: 'mra-customer-address-form',
    templateUrl: './customer-address-form.component.html',
    styleUrl: './customer-address-form.component.scss',
    imports: [
        FieldErrorDirective,
        FormField,
        MatButtonModule,
        MatFormFieldModule,
        MatIconModule,
        MatInputModule,
        MatTooltipModule,
    ],
    providers: [
        { provide: EDIT_ENTITY_SUB_FORM, useExisting: forwardRef((): typeof CustomerAddressFormComponent => CustomerAddressFormComponent) },
    ],
})
export class CustomerAddressFormComponent extends AbstractEditEntitySubForm<string, AddressFormModel> {
    public readonly customerId: InputSignal<string | undefined> = input<string | undefined>(undefined);
    public readonly type: InputSignal<AddressType> = input.required<AddressType>();
    public readonly address: InputSignal<CustomerAddress | undefined> = input<CustomerAddress | undefined>(undefined);

    protected readonly form: FieldTree<AddressFormModel> = form(
        signal(CustomerAddressFormComponent.toFormModel(undefined)),
        (path: SchemaPathTree<AddressFormModel>): void => {
            required(path.countryCode, { message: 'Required' });
            maxLength(path.countryCode, 2, { message: 'Must be 2 uppercase letters' });
            pattern(path.countryCode, /^[A-Z]{2}$/, { message: 'Must be 2 uppercase letters' });
        },
    );

    private readonly current: WritableSignal<CustomerAddress | undefined> = linkedSignal((): CustomerAddress | undefined =>
        this.address(),
    );
    private readonly title: Signal<string> = computed((): string =>
        this.type() === AddressType.Contact ? 'Contact address' : 'Billing address',
    );
    private readonly customerService: CustomerService = inject(CustomerService);
    private readonly dialogService: DialogService = inject(DialogService);

    public constructor() {
        super();
        effect((): void => {
            this.form().reset(CustomerAddressFormComponent.toFormModel(this.current()));
        });
    }

    private static toFormModel(address: CustomerAddress | undefined): AddressFormModel {
        return {
            countryCode: address?.countryCode ?? '',
            administrativeArea: address?.administrativeArea ?? '',
            locality: address?.locality ?? '',
            addressLine1: address?.addressLine1 ?? '',
            addressLine2: address?.addressLine2 ?? '',
            postalCode: address?.postalCode ?? '',
        };
    }

    public override isChanged(): boolean {
        return this.current() === undefined ? this.hasAnyValue() : this.form().dirty();
    }

    private hasAnyValue(): boolean {
        return Object.values(this.form().value()).some((value: string): boolean => value.trim() !== '');
    }

    public override submit(customerId: string): Promise<boolean> {
        const details: CustomerAddressDetails = this.toDetails();
        const request: Observable<CustomerAddress> =
            this.current() === undefined
                ? this.customerService.createAddress(customerId, { type: this.type(), ...details })
                : this.customerService.updateAddress(customerId, this.type(), details);

        return this.submitToServer(async (): Promise<void> => {
            const savedAddress: CustomerAddress = await firstValueFrom(request);
            this.current.set(savedAddress);
            this.form().reset(CustomerAddressFormComponent.toFormModel(savedAddress)); // Pristine again
        });
    }

    private toDetails(): CustomerAddressDetails {
        const value: AddressFormModel = this.form().value();
        return {
            countryCode: value.countryCode,
            administrativeArea: value.administrativeArea || undefined,
            locality: value.locality || undefined,
            addressLine1: value.addressLine1 || undefined,
            addressLine2: value.addressLine2 || undefined,
            postalCode: value.postalCode || undefined,
        };
    }

    private onCountryCodeInput(): void {
        const countryCode: WritableSignal<string> = this.form.countryCode().value;
        const upperCaseCountryCode: string = countryCode().toUpperCase();
        if (upperCaseCountryCode !== countryCode()) {
            countryCode.set(upperCaseCountryCode);
        }
    }

    private onDeleteClicked(): void {
        const action: Observable<OnSuccessfulSubmit> = this.customerService.deleteAddress(this.customerId()!, this.type()).pipe(
            take(1),
            tap((): void => {
                this.generalErrorMessage.set(null);
                this.current.set(undefined);
                this.form().reset(CustomerAddressFormComponent.toFormModel(undefined));
            }),
            map((): OnSuccessfulSubmit => ({ feedbackMessage: 'Deleted', closeContainer: true })),
        );
        this.dialogService.openDeleteConfirmationDialog(action);
    }
}
