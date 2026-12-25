import { inject, Injectable } from '@angular/core';
import { Observable, throwError } from 'rxjs';
import { API_BASE_URL } from '../../../core/config/api-base-url';
import type * as Types from './finance.types';

@Injectable({ providedIn: 'root' })
export class FinanceApi {
  private readonly base = inject(API_BASE_URL);

  createInvoice(body: Types.InvoiceRequest): Observable<Types.InvoiceResponse> {
    return this.pending('POST', `/api/invoices`, body, undefined);
  }

  getInvoice(invoiceId: number): Observable<Types.InvoiceResponse> {
    return this.pending(
      'GET',
      `/api/invoices/${encodeURIComponent(invoiceId)}`,
      undefined,
      undefined,
    );
  }

  listInvoices(
    projectId: number,
    query?: { status?: string },
  ): Observable<Array<Types.InvoiceResponse>> {
    return this.pending(
      'GET',
      `/api/projects/${encodeURIComponent(projectId)}/invoices`,
      undefined,
      query,
    );
  }

  updateInvoiceStatus(
    invoiceId: number,
    body: Types.InvoiceStatusUpdate,
  ): Observable<Types.InvoiceResponse> {
    return this.pending(
      'PATCH',
      `/api/invoices/${encodeURIComponent(invoiceId)}/status`,
      body,
      undefined,
    );
  }

  createTransaction(body: Types.TransactionRequest): Observable<Types.TransactionResponse> {
    return this.pending('POST', `/api/transactions`, body, undefined);
  }

  listTransactions(
    projectId: number,
    query?: { from?: string; to?: string },
  ): Observable<Array<Types.TransactionResponse>> {
    return this.pending(
      'GET',
      `/api/projects/${encodeURIComponent(projectId)}/transactions`,
      undefined,
      query,
    );
  }

  getSummary(projectId: number): Observable<Types.SummaryResponse> {
    return this.pending(
      'GET',
      `/api/projects/${encodeURIComponent(projectId)}/summary`,
      undefined,
      undefined,
    );
  }

  createCapitalContribution(
    body: Types.ContributionRequest,
  ): Observable<Types.ContributionResponse> {
    return this.pending('POST', `/api/capital-contributions`, body, undefined);
  }

  listCapitalContributions(projectId: number): Observable<Types.CapitalResponse> {
    return this.pending(
      'GET',
      `/api/projects/${encodeURIComponent(projectId)}/capital`,
      undefined,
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
