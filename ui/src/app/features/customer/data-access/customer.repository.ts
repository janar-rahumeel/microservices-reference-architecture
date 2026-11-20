import { inject, Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { PageResponse } from '@core/models/page-response.model';
import { environment } from '@env/environment';
import {
    AddressType,
    Customer,
    CustomerAddress,
    CustomerAddressDetails,
    CustomerListElement,
    CustomerSearchRequest,
    NewCustomer,
    NewCustomerAddress,
} from '../models/customer.model';

@Injectable({ providedIn: 'root' })
export class CustomerRepository {
    private static readonly BASE_URL: string = `${environment.apiUrl}/api/v2/customers`;

    private readonly httpClient: HttpClient = inject(HttpClient);

    public search(request: CustomerSearchRequest): Observable<PageResponse<CustomerListElement>> {
        let params: HttpParams = new HttpParams();

        if (request.partialName) {
            params = params.set('partialName', request.partialName);
        }

        if (request.partialCode) {
            params = params.set('partialCode', request.partialCode);
        }

        params = params.set('page', request.page);
        params = params.set('size', request.size);

        request.sort?.forEach((sort: string): void => {
            params = params.append('sort', sort);
        });

        return this.httpClient.get<PageResponse<CustomerListElement>>(CustomerRepository.BASE_URL, { params });
    }

    public get(id: string): Observable<Customer> {
        return this.httpClient.get<Customer>(`${CustomerRepository.BASE_URL}/${id}`);
    }

    public insert(newCustomer: NewCustomer): Observable<Customer> {
        return this.httpClient.post<Customer>(CustomerRepository.BASE_URL, newCustomer);
    }

    public update(id: string, customer: NewCustomer): Observable<Customer> {
        return this.httpClient.put<Customer>(`${CustomerRepository.BASE_URL}/${id}`, customer);
    }

    public delete(id: string): Observable<unknown> {
        return this.httpClient.delete<unknown>(`${CustomerRepository.BASE_URL}/${id}`);
    }

    public getAddresses(customerId: string): Observable<CustomerAddress[]> {
        return this.httpClient.get<CustomerAddress[]>(`${CustomerRepository.BASE_URL}/${customerId}/addresses`);
    }

    public createAddress(customerId: string, newAddress: NewCustomerAddress): Observable<CustomerAddress> {
        return this.httpClient.post<CustomerAddress>(`${CustomerRepository.BASE_URL}/${customerId}/addresses`, newAddress);
    }

    public updateAddress(customerId: string, type: AddressType, details: CustomerAddressDetails): Observable<CustomerAddress> {
        return this.httpClient.put<CustomerAddress>(this.addressUrl(customerId, type), details);
    }

    public deleteAddress(customerId: string, type: AddressType): Observable<unknown> {
        return this.httpClient.delete<unknown>(this.addressUrl(customerId, type));
    }

    private addressUrl(customerId: string, type: AddressType): string {
        return `${CustomerRepository.BASE_URL}/${customerId}/addresses/${type.toLowerCase()}`;
    }
}
