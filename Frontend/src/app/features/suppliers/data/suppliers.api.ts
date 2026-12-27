import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE_URL } from '../../../core/config/api-base-url';
import type * as Types from './suppliers.types';

@Injectable({ providedIn: 'root' })
export class SuppliersApi {
  private readonly base = inject(API_BASE_URL);
  private readonly http = inject(HttpClient);

  createSupplier(body: Types.SupplierRequest): Observable<Types.SupplierResponse> {
    return this.request('POST', `/api/suppliers`, body, undefined);
  }

  getSupplier(supplierId: string): Observable<Types.SupplierResponse> {
    return this.request(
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
    return this.request(
      'GET',
      `/api/projects/${encodeURIComponent(projectId)}/suppliers`,
      undefined,
      query,
    );
  }

  createOrder(body: Types.OrderRequest): Observable<Types.OrderResponse> {
    return this.request('POST', `/api/purchase-orders`, body, undefined);
  }

  listOrders(projectId: number): Observable<Array<Types.OrderResponse>> {
    return this.request('GET', `/api/purchase-orders`, undefined, { projectId });
  }

  getOrder(orderId: string): Observable<Types.OrderResponse> {
    return this.request(
      'GET',
      `/api/purchase-orders/${encodeURIComponent(orderId)}`,
      undefined,
      undefined,
    );
  }

  updateOrderStatus(
    orderId: string,
    body: Types.OrderStatusUpdate,
  ): Observable<Types.OrderResponse> {
    return this.request(
      'PATCH',
      `/api/purchase-orders/${encodeURIComponent(orderId)}/status`,
      body,
      undefined,
    );
  }

  private request<T>(method: string, path: string, body?: unknown, query?: object): Observable<T> {
    let params = new HttpParams();
    for (const [key, value] of Object.entries(query ?? {})) {
      if (value !== undefined && value !== null && value !== '') {
        params = params.set(key, String(value));
      }
    }
    return this.http.request<T>(method, this.base + path, { body, params });
  }
}
