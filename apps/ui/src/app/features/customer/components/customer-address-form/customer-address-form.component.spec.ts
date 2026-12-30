import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting, TestRequest } from '@angular/common/http/testing';
import { HarnessLoader } from '@angular/cdk/testing';
import { TestbedHarnessEnvironment } from '@angular/cdk/testing/testbed';
import { MATERIAL_ANIMATIONS } from '@angular/material/core';
import { MatButtonHarness } from '@angular/material/button/testing';
import { MatInputHarness } from '@angular/material/input/testing';
import { provideTranslateService } from '@ngx-translate/core';
import { environment } from '@env/environment';
import { CustomerService } from '../../data-access/customer.service';
import { AddressType, CustomerAddress } from '../../models/customer.model';
import { CustomerAddressFormComponent } from './customer-address-form.component';

describe('CustomerAddressFormComponent', () => {
  const addressesUrl: string = `${environment.apiUrl}/api/v2/customers/customer-1/addresses`;
  const customerAddress: CustomerAddress = {
    id: 'address-1',
    type: AddressType.Contact,
    countryCode: 'EE',
    locality: 'Tallinn',
    postalCode: '10111',
  };

  let fixture: ComponentFixture<CustomerAddressFormComponent>;
  let customerAddressFormComponent: CustomerAddressFormComponent;
  let harnessLoader: HarnessLoader;
  let httpTestingController: HttpTestingController;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideTranslateService(),
        CustomerService,
        { provide: MATERIAL_ANIMATIONS, useValue: { animationsDisabled: true } },
      ],
    });
    httpTestingController = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(CustomerAddressFormComponent);
    customerAddressFormComponent = fixture.componentInstance;
    harnessLoader = TestbedHarnessEnvironment.loader(fixture);
    fixture.componentRef.setInput('type', AddressType.Contact);
    await fixture.whenStable();
  });

  afterEach(() => {
    httpTestingController.verify();
  });

  describe('without an address', () => {
    it('upper-cases the country code', async () => {
      // given
      const matInputHarness: MatInputHarness = await getMatInputHarness('country');

      // when
      await (await matInputHarness.host()).sendKeys('ee');

      // then
      expect(await matInputHarness.getValue()).toBe('EE');
      expect(customerAddressFormComponent.validate()).toBe(true);
    });

    it('requires a valid country code once any field is filled in', async () => {
      // given
      // when
      await (await getMatInputHarness('address-level2')).setValue('Tallinn');

      // then
      expect(customerAddressFormComponent.isChanged()).toBe(true);
      expect(customerAddressFormComponent.validate()).toBe(false);
    });

    it('creates the address', async () => {
      // given
      await (await getMatInputHarness('country')).setValue('EE');
      await (await getMatInputHarness('address-level2')).setValue('Tallinn');
      await (await getMatInputHarness('postal-code')).setValue('10111');

      // when
      const submitted: Promise<boolean> = customerAddressFormComponent.submit('customer-1');

      // then
      const testRequest: TestRequest = httpTestingController.expectOne({ method: 'POST', url: addressesUrl });
      expect(JSON.parse(JSON.stringify(testRequest.request.body))).toEqual({
        type: AddressType.Contact,
        countryCode: 'EE',
        locality: 'Tallinn',
        postalCode: '10111',
      });
      testRequest.flush(customerAddress);
      expect(await submitted).toBe(true);
      expect(customerAddressFormComponent.isChanged()).toBe(false);
    });

    it('shows a rejection that matches no field as a general error', async () => {
      // given
      await (await getMatInputHarness('country')).setValue('EE');

      // when
      const submitted: Promise<boolean> = customerAddressFormComponent.submit('customer-1');

      // then
      httpTestingController
        .expectOne({ method: 'POST', url: addressesUrl })
        .flush({ errorCode: 'address.rejected', message: 'Address rejected' }, { status: 422, statusText: 'Unprocessable Entity' });
      expect(await submitted).toBe(false);
      await fixture.whenStable();
      expect(fixture.nativeElement.querySelector('[role="alert"]').textContent).toBe('Address rejected');
    });
  });

  describe('with an address', () => {
    beforeEach(async () => {
      fixture.componentRef.setInput('customerId', 'customer-1');
      fixture.componentRef.setInput('address', customerAddress);
      await fixture.whenStable();
    });

    it('updates the address by its type', async () => {
      // given
      await (await getMatInputHarness('address-level2')).setValue('Tartu');

      // when
      const submitted: Promise<boolean> = customerAddressFormComponent.submit('customer-1');

      // then
      const testRequest: TestRequest = httpTestingController.expectOne({ method: 'PUT', url: `${addressesUrl}/contact` });
      expect(JSON.parse(JSON.stringify(testRequest.request.body))).toEqual({ countryCode: 'EE', locality: 'Tartu', postalCode: '10111' });
      testRequest.flush({ ...customerAddress, locality: 'Tartu' });
      expect(await submitted).toBe(true);
      expect(customerAddressFormComponent.isChanged()).toBe(false);
    });

    it('deletes the address after confirmation', async () => {
      // given
      await (await harnessLoader.getHarness(MatButtonHarness.with({ selector: '[aria-label="Delete Contact address"]' }))).click();
      const documentHarnessLoader: HarnessLoader = TestbedHarnessEnvironment.documentRootLoader(fixture);

      // when
      await (await documentHarnessLoader.getHarness(MatButtonHarness.with({ text: 'Yes' }))).click();

      // then
      httpTestingController.expectOne({ method: 'DELETE', url: `${addressesUrl}/contact` }).flush(null);
      await fixture.whenStable();
      expect(await (await getMatInputHarness('country')).getValue()).toBe('');
      expect(await harnessLoader.getAllHarnesses(MatButtonHarness)).toEqual([]);
    });
  });

  async function getMatInputHarness(autocomplete: string): Promise<MatInputHarness> {
    return harnessLoader.getHarness(MatInputHarness.with({ selector: `[autocomplete="${autocomplete}"]` }));
  }
});
