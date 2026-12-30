import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting, TestRequest } from '@angular/common/http/testing';
import { HarnessLoader } from '@angular/cdk/testing';
import { TestbedHarnessEnvironment } from '@angular/cdk/testing/testbed';
import { MATERIAL_ANIMATIONS } from '@angular/material/core';
import { MatButtonHarness } from '@angular/material/button/testing';
import { MatDialogHarness } from '@angular/material/dialog/testing';
import { MatInputHarness } from '@angular/material/input/testing';
import { MatPaginatorHarness } from '@angular/material/paginator/testing';
import { MatTableHarness } from '@angular/material/table/testing';
import { provideTranslateService } from '@ngx-translate/core';
import { PageResponse } from '@core/models/page-response.model';
import { environment } from '@env/environment';
import { CustomerListElement, CustomerType } from '../../models/customer.model';
import { CustomerListComponent } from './customer-list.component';

describe('CustomerListComponent', () => {
  const customersUrl: string = `${environment.apiUrl}/api/v2/customers`;
  const pageResponse: PageResponse<CustomerListElement> = {
    elements: [
      { id: 'customer-1', type: CustomerType.LegalEntity, name: 'Gecko Solutions', code: '10000000' },
      { id: 'customer-2', type: CustomerType.Person, name: 'Mari Maasikas', code: '49001010000' },
    ],
    number: 0,
    size: 20,
    totalPages: 3,
    totalElements: 42,
  };

  let fixture: ComponentFixture<CustomerListComponent>;
  let harnessLoader: HarnessLoader;
  let httpTestingController: HttpTestingController;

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
    fixture = TestBed.createComponent(CustomerListComponent);
    harnessLoader = TestbedHarnessEnvironment.loader(fixture);
    await fixture.whenStable();
  });

  afterEach(() => {
    httpTestingController.verify();
  });

  it('loads the first page sorted by name', async () => {
    // given
    // when
    const testRequest: TestRequest = await expectSearch();
    testRequest.flush(pageResponse);
    await fixture.whenStable();

    // then
    expect(testRequest.request.params.keys()).toEqual(['page', 'size', 'sort']);
    expect(testRequest.request.params.get('page')).toBe('0');
    expect(testRequest.request.params.get('size')).toBe('20');
    expect(testRequest.request.params.getAll('sort')).toEqual(['name,ASC']);
    expect(await (await harnessLoader.getHarness(MatTableHarness)).getCellTextByIndex()).toEqual([
      [CustomerType.LegalEntity, 'Gecko Solutions', '10000000', 'editdelete'],
      [CustomerType.Person, 'Mari Maasikas', '49001010000', 'editdelete'],
    ]);
    expect(await (await harnessLoader.getHarness(MatPaginatorHarness)).getRangeLabel()).toBe('1 – 20 of 42');
  });

  it('tells when nothing is found', async () => {
    // given
    const testRequest: TestRequest = await expectSearch();

    // when
    testRequest.flush({ ...pageResponse, elements: [], totalElements: 0 });
    await fixture.whenStable();

    // then
    expect(fixture.nativeElement.querySelector('table [role="status"]').textContent).toBe('No data found');
  });

  it('searches by name and code', async () => {
    // given
    (await expectSearch()).flush(pageResponse);
    await (await harnessLoader.getHarness(MatInputHarness.with({ selector: '[aria-label="Search by name"]' }))).setValue('Gecko');
    await (await harnessLoader.getHarness(MatInputHarness.with({ selector: '[aria-label="Search by code"]' }))).setValue('100');

    // when
    await (await harnessLoader.getHarness(MatButtonHarness.with({ selector: '[aria-label="Search customers"]' }))).click();

    // then
    const testRequest: TestRequest = await expectSearch();
    expect(testRequest.request.params.get('partialName')).toBe('Gecko');
    expect(testRequest.request.params.get('partialCode')).toBe('100');
    testRequest.flush(pageResponse);
  });

  it('deletes the customer after confirmation and reloads the list', async () => {
    // given
    (await expectSearch()).flush(pageResponse);
    await fixture.whenStable();
    await (await harnessLoader.getHarness(MatButtonHarness.with({ selector: '[aria-label="Delete Gecko Solutions"]' }))).click();
    const documentHarnessLoader: HarnessLoader = TestbedHarnessEnvironment.documentRootLoader(fixture);

    // when
    await (await documentHarnessLoader.getHarness(MatButtonHarness.with({ text: 'Yes' }))).click();

    // then
    httpTestingController.expectOne({ method: 'DELETE', url: `${customersUrl}/customer-1` }).flush(null);
    (await expectSearch(3000)).flush({ ...pageResponse, elements: pageResponse.elements.slice(1), totalElements: 41 });
    expect(await documentHarnessLoader.getAllHarnesses(MatDialogHarness)).toEqual([]);
  });

  async function expectSearch(timeout?: number): Promise<TestRequest> {
    return vi.waitFor(
      (): TestRequest => httpTestingController.expectOne((request): boolean => request.method === 'GET' && request.url === customersUrl),
      { timeout },
    );
  }
});
