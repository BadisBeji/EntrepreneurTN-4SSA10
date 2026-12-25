import { inject, Injectable } from '@angular/core';
import { Observable, throwError } from 'rxjs';
import { API_BASE_URL } from '../../../core/config/api-base-url';
import type * as Types from './suppliers.types';

@Injectable({ providedIn: 'root' })
export class SuppliersApi {
  private readonly base = inject(API_BASE_URL);

  createSupplier(body: Types.SupplierRequest): Observable<Types.SupplierResponse> {
    return this.pending('POST', `/api/suppliers`, body, undefined);
  }

  getSupplier(supplierId: number): Observable<Types.SupplierResponse> {
    return this.pending(
      'GET',
      `/api/suppliers/${encodeURIComponent(supplierId)}`,
      undefined,
      undefined,
    );
  }

  listSuppliers(
    projectId: number,
    query?: { category?: string },
  ): Observable<Array<Types.SupplierResponse>> {
    return this.pending(
      'GET',
      `/api/projects/${encodeURIComponent(projectId)}/suppliers`,
      undefined,
      query,
    );
  }

  createOrder(body: Types.OrderRequest): Observable<Types.OrderResponse> {
    return this.pending('POST', `/api/purchase-orders`, body, undefined);
  }

  getOrder(orderId: number): Observable<Types.OrderResponse> {
    return this.pending(
      'GET',
      `/api/purchase-orders/${encodeURIComponent(orderId)}`,
      undefined,
      undefined,
    );
  }

  updateOrderStatus(
    orderId: number,
    body: Types.OrderStatusUpdate,
  ): Observable<Types.OrderResponse> {
    return this.pending(
      'PATCH',
      `/api/purchase-orders/${encodeURIComponent(orderId)}/status`,
      body,
      undefined,
    );
  }

  // TODO: implement the HTTP request here when this domain's screens are built.
  private pending<T>(
    method: string,
    path: string,
    _body?: unknown,
    _query?: object,
  ): Observable<T> {
    const url = this.base + path;
    return throwError(() => new Error('À implémenter : ' + method + ' ' + url));
  }
}
