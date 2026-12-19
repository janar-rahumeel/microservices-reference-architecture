import {inject, Service} from '@angular/core';
import {catchError, Observable, of} from 'rxjs';
import {Direction, PageResponse} from '@core/models/page-response.model';
import {EntityService} from '@shared/data-access/entity-service.model';
import {SearchService} from '@shared/data-access/search-service.model';
import {
    AddressType,
    Customer,
    CustomerAddress,
    CustomerAddressDetails,
    CustomerFilter,
    CustomerListElement,
    CustomerSearchRequest,
    NewCustomer,
    NewCustomerAddress,
} from '../models/customer.model';
import {CustomerRepository} from './customer.repository';

@Service({ autoProvided: false })
export class CustomerService implements SearchService<CustomerFilter, CustomerListElement>, EntityService<Customer, string> {
    private static readonly EMPTY_PAGE_RESPONSE: PageResponse<CustomerListElement> = {
        number: 0,
        size: 0,
        totalPages: 0,
        totalElements: 0,
        elements: [] as CustomerListElement[],
    };

    private readonly repository: CustomerRepository = inject(CustomerRepository);

    public search(
        filter: CustomerFilter,
        sortProperty: string,
        sortDirection: Direction,
        pageIndex = 0,
        pageSize = 20,
    ): Observable<PageResponse<CustomerListElement>> {
        const request: CustomerSearchRequest = {
            partialName: filter.partialName || undefined,
            partialCode: filter.partialCode || undefined,
            sort: [`${sortProperty},${sortDirection}`],
            page: pageIndex,
            size: pageSize,
        };
        return this.repository.search(request).pipe(
            catchError(() => of(CustomerService.EMPTY_PAGE_RESPONSE)),
        );
    }

    public get(id: string): Observable<Customer> {
        return this.repository.get(id);
    }

    public insert(customer: Customer): Observable<Customer> {
        return this.repository.insert(customer);
    }

    public update(customer: Customer): Observable<Customer> {
        const { id, ...newCustomer } = customer;
        return this.repository.update(id, newCustomer as NewCustomer);
    }

    public delete(customerListElement: CustomerListElement): Observable<unknown> {
        return this.repository.delete(customerListElement.id);
    }

    public getAddresses(customerId: string): Observable<CustomerAddress[]> {
        return this.repository.getAddresses(customerId);
    }

    public createAddress(customerId: string, newAddress: NewCustomerAddress): Observable<CustomerAddress> {
        return this.repository.createAddress(customerId, newAddress);
    }

    public updateAddress(customerId: string, type: AddressType, details: CustomerAddressDetails): Observable<CustomerAddress> {
        return this.repository.updateAddress(customerId, type, details);
    }

    public deleteAddress(customerId: string, type: AddressType): Observable<unknown> {
        return this.repository.deleteAddress(customerId, type);
    }

}
