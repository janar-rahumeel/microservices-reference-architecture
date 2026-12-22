import { Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting, TestRequest } from '@angular/common/http/testing';
import { HarnessLoader } from '@angular/cdk/testing';
import { TestbedHarnessEnvironment } from '@angular/cdk/testing/testbed';
import { MATERIAL_ANIMATIONS } from '@angular/material/core';
import { MatButtonHarness } from '@angular/material/button/testing';
import { MatDialogHarness } from '@angular/material/dialog/testing';
import { MatFormFieldHarness } from '@angular/material/form-field/testing';
import { MatInputHarness } from '@angular/material/input/testing';
import { MatSelectHarness } from '@angular/material/select/testing';
import { MatSnackBarHarness } from '@angular/material/snack-bar/testing';
import { provideTranslateService } from '@ngx-translate/core';
import { environment } from '@env/environment';
import { DialogService } from '@shared/dialog/dialog.service';
import { AddressType, Customer, CustomerType, LegalEntityCustomer } from '../../models/customer.model';
import { CustomerFormComponent } from './customer-form.component';

@Component({ template: '' })
class DialogHostComponent {}

describe('CustomerFormComponent', () => {
  const customersUrl: string = `${environment.apiUrl}/api/v2/customers`;
  const legalEntityCustomer: LegalEntityCustomer = {
    id: 'customer-1',
    type: CustomerType.LegalEntity,
    name: 'Gecko Solutions',
    registrationCode: '10000000',
  };

  let fixture: ComponentFixture<DialogHostComponent>;
  let harnessLoader: HarnessLoader;
  let httpTestingController: HttpTestingController;
  let dialogService: DialogService;

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideTranslateService(),
        { provide: MATERIAL_ANIMATIONS, useValue: { animationsDisabled: true } },
      ],
    });
    httpTestingController = TestBed.inject(HttpTestingController);
    dialogService = TestBed.inject(DialogService);
    fixture = TestBed.createComponent(DialogHostComponent);
    harnessLoader = TestbedHarnessEnvironment.documentRootLoader(fixture);
    await fixture.whenStable();
  });

  afterEach(() => {
    httpTestingController.verify();
  });

  describe('creating', () => {
    beforeEach(async () => {
      dialogService.openCreateEntityDialog(CustomerFormComponent);
      await fixture.whenStable();
    });

    it('switches to legal entity fields', async () => {
      // given
      // when
      await (await harnessLoader.getHarness(MatSelectHarness)).clickOptions({ text: CustomerType.LegalEntity });

      // then
      expect(await getLabels()).toEqual(expect.arrayContaining(['Name', 'Registration Code']));
      expect(await getLabels()).not.toContain('First Name');
    });

    it('does not save an invalid customer', async () => {
      // given
      // when
      await clickSave();

      // then
      httpTestingController.expectNone({ method: 'POST', url: customersUrl });
    });

    it('creates the customer and keeps the dialog open for editing', async () => {
      // given
      await setMatInputHarnessValue('First Name', 'Mari');
      await setMatInputHarnessValue('Last Name', 'Maasikas');
      await setMatInputHarnessValue('Personal Identification Code', '49001010000');

      // when
      await clickSave();

      // then
      const testRequest: TestRequest = httpTestingController.expectOne({ method: 'POST', url: customersUrl });
      expect(testRequest.request.body).toEqual({
        type: CustomerType.Person,
        firstName: 'Mari',
        lastName: 'Maasikas',
        personalIdentificationCode: '49001010000',
      });
      testRequest.flush({ ...testRequest.request.body, id: 'customer-2' } satisfies Customer);
      await vi.waitFor((): void => {
        httpTestingController.expectOne({ method: 'GET', url: `${customersUrl}/customer-2/addresses` }).flush([]);
      });
      await expectSnackBarMessage('Created');
      expect(await (await harnessLoader.getHarness(MatDialogHarness)).getTitleText()).toBe('Customer (Edit)');
    });
  });

  describe('editing', () => {
    beforeEach(async () => {
      dialogService.openEditEntityDialog(CustomerFormComponent, 'customer-1');
      await fixture.whenStable();
      httpTestingController.expectOne({ method: 'GET', url: `${customersUrl}/customer-1` }).flush(legalEntityCustomer);
      await vi.waitFor((): void => {
        httpTestingController
          .expectOne({ method: 'GET', url: `${customersUrl}/customer-1/addresses` })
          .flush([{ id: 'address-1', type: AddressType.Billing, countryCode: 'EE', locality: 'Tartu' }]);
      });
      await fixture.whenStable();
    });

    it('updates the customer', async () => {
      // given
      await setMatInputHarnessValue('Name', 'Gecko Solutions OÜ');

      // when
      await clickSave();

      // then
      const testRequest: TestRequest = httpTestingController.expectOne({ method: 'PUT', url: `${customersUrl}/customer-1` });
      expect(testRequest.request.body).toEqual({
        type: CustomerType.LegalEntity,
        name: 'Gecko Solutions OÜ',
        registrationCode: '10000000',
      });
      testRequest.flush({ ...legalEntityCustomer, name: 'Gecko Solutions OÜ' });
      await expectSnackBarMessage('Updated');
    });

    it('shows a rejection that matches no field in the dialog', async () => {
      // given
      // when
      await clickSave();

      // then
      httpTestingController
        .expectOne({ method: 'PUT', url: `${customersUrl}/customer-1` })
        .flush(
          { errorCode: 'VALIDATION', fieldErrors: [{ field: 'vatNumber', code: 'Invalid VAT number' }] },
          { status: 422, statusText: 'Unprocessable Entity' },
        );
      await vi.waitFor((): void => {
        expect(document.querySelector('mat-dialog-container [role="alert"]')?.textContent?.trim()).toBe('Invalid VAT number');
      });
    });
  });

  async function getMatFormFieldHarness(label: string): Promise<MatFormFieldHarness> {
    return harnessLoader.getHarness(MatFormFieldHarness.with({ floatingLabelText: label }));
  }

  async function setMatInputHarnessValue(label: string, value: string): Promise<void> {
    await (await (await getMatFormFieldHarness(label)).getControl(MatInputHarness))!.setValue(value);
  }

  async function getLabels(): Promise<(string | null)[]> {
    const matFormFieldHarnesses: MatFormFieldHarness[] = await harnessLoader.getAllHarnesses(MatFormFieldHarness);
    return Promise.all(matFormFieldHarnesses.map((matFormFieldHarness: MatFormFieldHarness) => matFormFieldHarness.getLabel()));
  }

  async function expectSnackBarMessage(message: string): Promise<void> {
    await vi.waitFor(async (): Promise<void> => {
      expect(await (await harnessLoader.getHarness(MatSnackBarHarness)).getMessage()).toBe(message);
    });
  }

  async function clickSave(): Promise<void> {
    await (await harnessLoader.getHarness(MatButtonHarness.with({ text: 'Save' }))).click();
  }
});
