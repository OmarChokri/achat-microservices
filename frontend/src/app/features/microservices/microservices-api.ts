import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface CatalogProduct {
  id: string;
  name: string;
  price: number;
  category: string;
}

export interface MicroserviceOrder {
  orderId: string;
  productId: string;
  quantity: number;
  status: string;
  createdAt: string;
}

export interface CreateOrderResponse {
  orderId: string;
  status: string;
}

export interface MicroserviceInvoiceDetail {
  idDetailFacture: number;
  productId: string;
  qteCommandee: number;
  prixUnitaire: number;
  pourcentageRemise: number;
  prixTotalDetail: number;
  montantRemise: number;
}

export interface MicroserviceInvoice {
  idFacture: number;
  fournisseurId: number;
  montantRemise: number;
  montantFacture: number;
  dateCreationFacture: string;
  archivee: boolean;
  detailsFacture: MicroserviceInvoiceDetail[];
}

export interface CreateInvoiceRequest {
  fournisseurId: number;
  detailsFacture: {
    productId: string;
    qteCommandee: number;
    prixUnitaire: number;
    pourcentageRemise: number;
  }[];
}

@Injectable({ providedIn: 'root' })
export class MicroservicesApi {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = environment.microservicesApiUrl;

  listProducts(): Observable<CatalogProduct[]> {
    return this.http.get<CatalogProduct[]>(`${this.baseUrl}/product/api/products`);
  }

  listOrders(): Observable<MicroserviceOrder[]> {
    return this.http.get<MicroserviceOrder[]>(`${this.baseUrl}/api/orders`);
  }

  createOrder(request: { productId: string; quantity: number }): Observable<CreateOrderResponse> {
    return this.http.post<CreateOrderResponse>(`${this.baseUrl}/api/orders`, request);
  }

  cancelOrder(orderId: string): Observable<void> {
    return this.http.post<void>(
      `${this.baseUrl}/api/orders/${encodeURIComponent(orderId)}/cancel`,
      null,
    );
  }

  listInvoices(): Observable<MicroserviceInvoice[]> {
    return this.http.get<MicroserviceInvoice[]>(`${this.baseUrl}/api/factures`);
  }

  createInvoice(request: CreateInvoiceRequest): Observable<MicroserviceInvoice> {
    return this.http.post<MicroserviceInvoice>(`${this.baseUrl}/api/factures`, request);
  }
}
