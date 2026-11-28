import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MicroservicesApi } from './microservices-api';

describe('MicroservicesApi', () => {
  let api: MicroservicesApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [MicroservicesApi, provideHttpClient(), provideHttpClientTesting()],
    });
    api = TestBed.inject(MicroservicesApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('loads products through the API Gateway product route', () => {
    api.listProducts().subscribe();

    const request = http.expectOne('/ms-api/product/api/products');
    expect(request.request.method).toBe('GET');
    request.flush([]);
  });

  it('sends an order cancellation to the CQRS endpoint', () => {
    api.cancelOrder('order-1').subscribe();

    const request = http.expectOne('/ms-api/api/orders/order-1/cancel');
    expect(request.request.method).toBe('POST');
    request.flush(null);
  });

  it('submits the invoice payload to the facture service', () => {
    const payload = {
      fournisseurId: 42,
      detailsFacture: [
        { productId: 'p-1', qteCommandee: 2, prixUnitaire: 1200, pourcentageRemise: 10 },
      ],
    };
    api.createInvoice(payload).subscribe();

    const request = http.expectOne('/ms-api/api/factures');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(payload);
    request.flush({});
  });
});
