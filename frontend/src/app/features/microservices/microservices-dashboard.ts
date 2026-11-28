import { CurrencyPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MatFormField, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatOption, MatSelect } from '@angular/material/select';
import { BehaviorSubject, finalize, switchMap } from 'rxjs';
import { loadState } from '../../core/api/load-state';
import { NotificationService } from '../../core/services/notification.service';
import { AsyncState } from '../../shared/components/async-state';
import { EmptyState } from '../../shared/components/empty-state';
import { PageHeader } from '../../shared/components/page-header';
import { MicroservicesApi } from './microservices-api';

@Component({
  selector: 'app-microservices-dashboard',
  imports: [
    AsyncState,
    CurrencyPipe,
    EmptyState,
    MatButton,
    MatFormField,
    MatInput,
    MatLabel,
    MatOption,
    MatSelect,
    PageHeader,
    ReactiveFormsModule,
  ],
  template: `
    <app-page-header title="Microservices">
      <button mat-button type="button" (click)="reloadAll()">Refresh data</button>
    </app-page-header>
    <p class="intro">
      Manage the Product, Order and Facture services through the Spring Cloud API Gateway.
      The order list uses an eventually consistent CQRS projection; refresh if a new order is not
      visible yet.
    </p>

    <section class="panel">
      <h2>Product catalog</h2>
      <app-async-state [state]="productsState()" (retry)="reloadProducts()">
        @if (productsState().data; as products) {
          @if (products.length) {
            <div class="table-wrap">
              <table>
                <thead><tr><th>Product ID</th><th>Name</th><th>Category</th><th>Price</th></tr></thead>
                <tbody>
                  @for (product of products; track product.id) {
                    <tr>
                      <td>{{ product.id }}</td>
                      <td>{{ product.name }}</td>
                      <td>{{ product.category }}</td>
                      <td>{{ product.price | currency }}</td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          } @else {
            <app-empty-state message="No products are available." />
          }
        }
      </app-async-state>
    </section>

    <div class="grid">
      <section class="panel">
        <h2>Orders</h2>
        <form class="form" [formGroup]="orderForm" (ngSubmit)="createOrder()">
          <mat-form-field>
            <mat-label>Product</mat-label>
            <mat-select formControlName="productId">
              @for (product of productsState().data ?? []; track product.id) {
                <mat-option [value]="product.id">{{ product.name }} ({{ product.id }})</mat-option>
              }
            </mat-select>
          </mat-form-field>
          <mat-form-field>
            <mat-label>Quantity</mat-label>
            <input matInput type="number" min="1" formControlName="quantity" />
          </mat-form-field>
          <button mat-flat-button type="submit" [disabled]="orderForm.invalid || orderPending()">
            {{ orderPending() ? 'Creating…' : 'Create order' }}
          </button>
        </form>

        <app-async-state [state]="ordersState()" (retry)="reloadOrders()">
          @if (ordersState().data; as orders) {
            @if (orders.length) {
              <div class="table-wrap">
                <table>
                  <thead><tr><th>Order</th><th>Product</th><th>Qty</th><th>Status</th><th></th></tr></thead>
                  <tbody>
                    @for (order of orders; track order.orderId) {
                      <tr>
                        <td class="id">{{ order.orderId }}</td>
                        <td>{{ order.productId }}</td>
                        <td>{{ order.quantity }}</td>
                        <td>{{ order.status }}</td>
                        <td>
                          @if (order.status === 'CREATED') {
                            <button mat-button type="button" (click)="cancelOrder(order.orderId)">
                              Cancel
                            </button>
                          }
                        </td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
            } @else {
              <app-empty-state message="No orders yet." />
            }
          }
        </app-async-state>
      </section>

      <section class="panel">
        <h2>Invoices</h2>
        <form class="form" [formGroup]="invoiceForm" (ngSubmit)="createInvoice()">
          <mat-form-field>
            <mat-label>Supplier ID</mat-label>
            <input matInput type="number" min="1" formControlName="fournisseurId" />
          </mat-form-field>
          <mat-form-field>
            <mat-label>Product</mat-label>
            <mat-select formControlName="productId" (selectionChange)="updateInvoicePrice($event.value)">
              @for (product of productsState().data ?? []; track product.id) {
                <mat-option [value]="product.id">{{ product.name }} ({{ product.id }})</mat-option>
              }
            </mat-select>
          </mat-form-field>
          <div class="form-row">
            <mat-form-field>
              <mat-label>Quantity</mat-label>
              <input matInput type="number" min="1" formControlName="quantity" />
            </mat-form-field>
            <mat-form-field>
              <mat-label>Unit price</mat-label>
              <input matInput type="number" min="0" step="0.01" formControlName="unitPrice" />
            </mat-form-field>
            <mat-form-field>
              <mat-label>Discount (%)</mat-label>
              <input matInput type="number" min="0" max="100" formControlName="discount" />
            </mat-form-field>
          </div>
          <button mat-flat-button type="submit" [disabled]="invoiceForm.invalid || invoicePending()">
            {{ invoicePending() ? 'Creating…' : 'Create invoice' }}
          </button>
        </form>

        <app-async-state [state]="invoicesState()" (retry)="reloadInvoices()">
          @if (invoicesState().data; as invoices) {
            @if (invoices.length) {
              <div class="table-wrap">
                <table>
                  <thead><tr><th>Invoice</th><th>Supplier</th><th>Date</th><th>Total</th></tr></thead>
                  <tbody>
                    @for (invoice of invoices; track invoice.idFacture) {
                      <tr>
                        <td>#{{ invoice.idFacture }}{{ invoice.archivee ? ' (archived)' : '' }}</td>
                        <td>{{ invoice.fournisseurId }}</td>
                        <td>{{ invoice.dateCreationFacture }}</td>
                        <td>{{ invoice.montantFacture | currency }}</td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
            } @else {
              <app-empty-state message="No invoices yet." />
            }
          }
        </app-async-state>
      </section>
    </div>
  `,
  styleUrl: './microservices-dashboard.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export default class MicroservicesDashboard {
  private readonly api = inject(MicroservicesApi);
  private readonly notifications = inject(NotificationService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly reloadProducts$ = new BehaviorSubject<void>(undefined);
  private readonly reloadOrders$ = new BehaviorSubject<void>(undefined);
  private readonly reloadInvoices$ = new BehaviorSubject<void>(undefined);

  protected readonly productsState = toSignal(
    this.reloadProducts$.pipe(switchMap(() => loadState(this.api.listProducts()))),
    { requireSync: true },
  );
  protected readonly ordersState = toSignal(
    this.reloadOrders$.pipe(switchMap(() => loadState(this.api.listOrders()))),
    { requireSync: true },
  );
  protected readonly invoicesState = toSignal(
    this.reloadInvoices$.pipe(switchMap(() => loadState(this.api.listInvoices()))),
    { requireSync: true },
  );
  protected readonly orderPending = signal(false);
  protected readonly invoicePending = signal(false);

  protected readonly orderForm = new FormGroup({
    productId: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    quantity: new FormControl(1, { nonNullable: true, validators: [Validators.min(1)] }),
  });

  protected readonly invoiceForm = new FormGroup({
    fournisseurId: new FormControl(42, {
      nonNullable: true,
      validators: [Validators.required, Validators.min(1)],
    }),
    productId: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    quantity: new FormControl(1, { nonNullable: true, validators: [Validators.min(1)] }),
    unitPrice: new FormControl(0, { nonNullable: true, validators: [Validators.min(0)] }),
    discount: new FormControl(0, {
      nonNullable: true,
      validators: [Validators.min(0), Validators.max(100)],
    }),
  });

  protected reloadAll(): void {
    this.reloadProducts();
    this.reloadOrders();
    this.reloadInvoices();
  }

  protected reloadProducts(): void {
    this.reloadProducts$.next();
  }

  protected reloadOrders(): void {
    this.reloadOrders$.next();
  }

  protected reloadInvoices(): void {
    this.reloadInvoices$.next();
  }

  protected updateInvoicePrice(productId: string): void {
    const product = this.productsState().data?.find((item) => item.id === productId);
    if (product) {
      this.invoiceForm.controls.unitPrice.setValue(product.price);
    }
  }

  protected createOrder(): void {
    if (this.orderForm.invalid || this.orderPending()) {
      return;
    }
    this.orderPending.set(true);
    this.api
      .createOrder(this.orderForm.getRawValue())
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.orderPending.set(false)),
      )
      .subscribe({
        next: (order) => {
          this.notifications.success(`Order ${order.orderId} created`);
          this.orderForm.reset();
          this.reloadOrders();
        },
        error: (error: unknown) => this.notifications.error(error),
      });
  }

  protected cancelOrder(orderId: string): void {
    this.api
      .cancelOrder(orderId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.notifications.success('Order cancelled');
          this.reloadOrders();
        },
        error: (error: unknown) => this.notifications.error(error),
      });
  }

  protected createInvoice(): void {
    if (this.invoiceForm.invalid || this.invoicePending()) {
      return;
    }
    const { fournisseurId, productId, quantity, unitPrice, discount } =
      this.invoiceForm.getRawValue();
    this.invoicePending.set(true);
    this.api
      .createInvoice({
        fournisseurId,
        detailsFacture: [
          {
            productId,
            qteCommandee: quantity,
            prixUnitaire: unitPrice,
            pourcentageRemise: discount,
          },
        ],
      })
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.invoicePending.set(false)),
      )
      .subscribe({
        next: (invoice) => {
          this.notifications.success(`Invoice #${invoice.idFacture} created`);
          this.invoiceForm.reset();
          this.reloadInvoices();
        },
        error: (error: unknown) => this.notifications.error(error),
      });
  }
}
