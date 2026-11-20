import {
    ChangeDetectionStrategy,
    Component,
    computed,
    effect,
    inject,
    input,
    InputSignal,
    linkedSignal,
    Signal,
    WritableSignal,
} from '@angular/core';
import { AbstractControl, FormControl, FormGroup, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatTooltipModule } from '@angular/material/tooltip';
import { map, Observable, take, tap } from 'rxjs';
import { DialogService } from '@shared/dialog/dialog.service';
import { FieldErrorDirective } from '@shared/directives/field-error.directive';
import { OnSuccessfulSubmit } from '@shared/models/submit-result.model';
import { CustomerService } from '../../data-access/customer.service';
import { AddressType, CustomerAddress, CustomerAddressDetails } from '../../models/customer.model';
import {AbstractEditEntitySubForm} from "@shared/edit-entity/abstract-edit-entity-sub-form";

type AddressFormGroup = FormGroup<{
    countryCode: FormControl<string>;
    administrativeArea: FormControl<string>;
    locality: FormControl<string>;
    addressLine1: FormControl<string>;
    addressLine2: FormControl<string>;
    postalCode: FormControl<string>;
}>;

interface AddressFormValue {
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
        MatButtonModule,
        MatFormFieldModule,
        MatIconModule,
        MatInputModule,
        MatTooltipModule,
        ReactiveFormsModule,
    ],
    changeDetection: ChangeDetectionStrategy.OnPush,
})
export class CustomerAddressFormComponent extends AbstractEditEntitySubForm<string> {
    public readonly customerId: InputSignal<string | undefined> = input<string | undefined>(undefined);
    public readonly type: InputSignal<AddressType> = input.required<AddressType>();
    public readonly address: InputSignal<CustomerAddress | undefined> = input<CustomerAddress | undefined>(undefined);

    protected readonly current: WritableSignal<CustomerAddress | undefined> = linkedSignal((): CustomerAddress | undefined =>
        this.address(),
    );
    protected readonly title: Signal<string> = computed((): string =>
        this.type() === AddressType.Contact ? 'Contact address' : 'Billing address',
    );
    protected readonly form: AddressFormGroup = new FormGroup({
        countryCode: new FormControl('', {
            nonNullable: true,
            validators: [Validators.required, CustomerAddressFormComponent.countryCodeValidator],
        }),
        administrativeArea: new FormControl('', { nonNullable: true }),
        locality: new FormControl('', { nonNullable: true }),
        addressLine1: new FormControl('', { nonNullable: true }),
        addressLine2: new FormControl('', { nonNullable: true }),
        postalCode: new FormControl('', { nonNullable: true }),
    });

    private readonly customerService: CustomerService = inject(CustomerService);
    private readonly dialogService: DialogService = inject(DialogService);

    public constructor() {
        super();
        effect((): void => {
            this.form.reset(CustomerAddressFormComponent.toFormValue(this.current()));
        });
    }

    private static countryCodeValidator(control: AbstractControl<string>): ValidationErrors | null {
        const value: string = control.value;
        return !value || /^[A-Z]{2}$/.test(value) ? null : { countryCode: 'Must be 2 uppercase letters' };
    }

    private static toFormValue(address: CustomerAddress | undefined): AddressFormValue {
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
        return this.current() === undefined ? this.hasAnyValue() : this.form.dirty;
    }

    private hasAnyValue(): boolean {
        return Object.values(this.form.getRawValue()).some((value: string): boolean => value.trim() !== '');
    }

    public override submit(customerId: string): Observable<CustomerAddress> {
        const details: CustomerAddressDetails = this.toDetails();
        const request: Observable<CustomerAddress> =
            this.current() === undefined
                ? this.customerService.createAddress(customerId, { type: this.type(), ...details })
                : this.customerService.updateAddress(customerId, this.type(), details);

        return request.pipe(
            tap((savedAddress: CustomerAddress): void => {
                this.current.set(savedAddress);
                this.form.reset(CustomerAddressFormComponent.toFormValue(savedAddress)); // Pristine again
            }),
        );
    }

    protected onCountryCodeInput(): void {
        const countryCode: FormControl<string> = this.form.controls.countryCode;
        const upperCaseCountryCode: string = countryCode.value.toUpperCase();
        if (upperCaseCountryCode !== countryCode.value) {
            countryCode.setValue(upperCaseCountryCode);
        }
    }

    protected onDeleteClicked(): void {
        const action: Observable<OnSuccessfulSubmit> = this.customerService.deleteAddress(this.customerId()!, this.type()).pipe(
            take(1),
            tap((): void => {
                this.generalErrorMessage.set(null);
                this.current.set(undefined);
                this.form.reset(CustomerAddressFormComponent.toFormValue(undefined));
            }),
            map((): OnSuccessfulSubmit => ({ feedbackMessage: 'Deleted', closeContainer: true })),
        );
        this.dialogService.openDeleteConfirmationDialog(action);
    }

    private toDetails(): CustomerAddressDetails {
        const value: AddressFormValue = this.form.getRawValue();
        return {
            countryCode: value.countryCode,
            administrativeArea: value.administrativeArea || undefined,
            locality: value.locality || undefined,
            addressLine1: value.addressLine1 || undefined,
            addressLine2: value.addressLine2 || undefined,
            postalCode: value.postalCode || undefined,
        };
    }
}
