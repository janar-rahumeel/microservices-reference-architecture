export enum CustomerType {
    Person = 'PERSON',
    LegalEntity = 'LEGAL_ENTITY',
}

export interface CustomerFilter {
    partialName?: string;
    partialCode?: string;
}

export interface CustomerSearchRequest {
    partialName?: string;
    partialCode?: string;
    page: number;
    size: number;
    sort?: string[];
}

export interface CustomerListElement {
    id: string;
    type: CustomerType;
    name: string;
    code: string;
}

export type NewCustomer = NewPersonCustomer | NewLegalEntityCustomer;

export interface NewPersonCustomer {
    type: CustomerType.Person;
    firstName: string;
    lastName: string;
    personalIdentificationCode: string;
}

export interface NewLegalEntityCustomer {
    type: CustomerType.LegalEntity;
    name: string;
    registrationCode: string;
}

export type Customer = PersonCustomer | LegalEntityCustomer;

export interface PersonCustomer {
    type: CustomerType.Person;
    id: string;
    firstName: string;
    lastName: string;
    personalIdentificationCode: string;
}

export interface LegalEntityCustomer {
    type: CustomerType.LegalEntity;
    id: string;
    name: string;
    registrationCode: string;
}

export enum AddressType {
    Contact = 'CONTACT',
    Billing = 'BILLING',
}

export interface CustomerAddressDetails {
    countryCode: string;
    administrativeArea?: string;
    locality?: string;
    addressLine1?: string;
    addressLine2?: string;
    postalCode?: string;
}

export interface NewCustomerAddress extends CustomerAddressDetails {
    type: AddressType;
}

export interface CustomerAddress extends NewCustomerAddress {
    id: string;
}
