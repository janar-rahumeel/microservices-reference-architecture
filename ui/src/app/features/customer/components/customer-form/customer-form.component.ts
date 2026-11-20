import {
    AfterViewInit,
    ChangeDetectionStrategy,
    Component,
    computed,
    effect,
    forwardRef,
    inject,
    Signal,
    signal,
    viewChild,
    WritableSignal,
} from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelect, MatSelectChange, MatSelectModule } from '@angular/material/select';
import { AbstractEditEntityForm } from '@shared/edit-entity/abstract-edit-entity.form';
import { EDIT_ENTITY_SUB_FORM_HOST } from '@shared/edit-entity/abstract-edit-entity-sub-form';
import { FieldErrorDirective } from '@shared/directives/field-error.directive';
import { CustomerService } from '../../data-access/customer.service';
import { CustomerAddressFormComponent } from '../customer-address-form/customer-address-form.component';
import { AddressType, Customer, CustomerAddress, CustomerType } from '../../models/customer.model';

@Component({
    selector: 'mra-customer-form',
    templateUrl: './customer-form.component.html',
    styleUrl: './customer-form.component.scss',
    imports: [
        CustomerAddressFormComponent,
        FieldErrorDirective,
        MatFormFieldModule,
        MatInputModule,
        MatSelectModule,
        ReactiveFormsModule,
    ],
    providers: [
        CustomerService,
        { provide: EDIT_ENTITY_SUB_FORM_HOST, useExisting: forwardRef((): typeof CustomerFormComponent => CustomerFormComponent) },
    ],
    changeDetection: ChangeDetectionStrategy.OnPush,
})
export class CustomerFormComponent extends AbstractEditEntityForm<CustomerService, Customer, string> implements AfterViewInit {
    protected readonly types: Signal<CustomerType[]> = signal([CustomerType.Person, CustomerType.LegalEntity]);
    protected readonly selectedType: WritableSignal<CustomerType> = signal(CustomerType.Person);
    protected readonly entityForm: Signal<FormGroup> = computed(() =>
        this.selectedType() === CustomerType.Person ? this.personForm : this.legalEntityForm,
    );

    private readonly typeMatSelect: Signal<MatSelect> = viewChild.required('typeMatSelect');
    private readonly personForm: FormGroup = new FormGroup({
        type: new FormControl(CustomerType.Person, Validators.required),
        firstName: new FormControl(undefined, Validators.required),
        lastName: new FormControl(undefined, Validators.required),
        personalIdentificationCode: new FormControl(undefined, [Validators.required, Validators.pattern(/^\d{11}$/)]),
    });
    private readonly legalEntityForm: FormGroup = new FormGroup({
        type: new FormControl(CustomerType.LegalEntity, Validators.required),
        name: new FormControl(undefined, Validators.required),
        registrationCode: new FormControl(undefined, Validators.required),
    });

    private readonly addresses: WritableSignal<CustomerAddress[]> = signal([]);
    private loadedAddressesCustomerId?: string;

    protected readonly AddressType: typeof AddressType = AddressType;
    protected readonly contactAddress: Signal<CustomerAddress | undefined> = computed((): CustomerAddress | undefined =>
        this.addresses().find((address: CustomerAddress): boolean => address.type === AddressType.Contact),
    );
    protected readonly billingAddress: Signal<CustomerAddress | undefined> = computed((): CustomerAddress | undefined =>
        this.addresses().find((address: CustomerAddress): boolean => address.type === AddressType.Billing),
    );

    public constructor() {
        super(inject(CustomerService));

        effect((): void => {
            const customer: Customer | undefined = this.entity();
            if (!customer) {
                return;
            }

            this.selectedType.set(customer.type);

            if (customer.id && customer.id !== this.loadedAddressesCustomerId) {
                this.personForm.get('type')?.disable({ emitEvent: false });
                this.legalEntityForm.get('type')?.disable({ emitEvent: false });

                this.loadedAddressesCustomerId = customer.id;
                this.subscribeOnce(this.entityService.getAddresses(customer.id), (addresses: CustomerAddress[]): void =>
                    this.addresses.set(addresses),
                );
            }
        });
    }

    public override getDisplayWidth(): number {
        return 440;
    }

    protected override isContainerClosedAfterInsert(): boolean {
        return false;
    }

    public ngAfterViewInit(): void {
        this.subscribe(this.typeMatSelect().selectionChange, (matSelectChange: MatSelectChange): void => {
            this.selectedType.set(matSelectChange.value as CustomerType);
        });
    }

    protected onInit(): void {
        // Do nothing
    }

    protected override getTitle(): string {
        return 'Customer';
    }

    protected isPersonFieldsVisible(): boolean {
        return this.selectedType() === CustomerType.Person;
    }

    protected isLegalEntityFieldsVisible(): boolean {
        return this.selectedType() === CustomerType.LegalEntity;
    }
}
