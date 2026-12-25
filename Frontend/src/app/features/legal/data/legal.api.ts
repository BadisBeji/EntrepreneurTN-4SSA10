import { inject, Injectable } from '@angular/core';
import { Observable, throwError } from 'rxjs';
import { API_BASE_URL } from '../../../core/config/api-base-url';
import type * as Types from './legal.types';

@Injectable({ providedIn: 'root' })
export class LegalApi {
  private readonly base = inject(API_BASE_URL);

  listProcedures(query?: { projectType?: string }): Observable<Array<Types.ProcedureResponse>> {
    return this.pending('GET', `/api/procedures`, undefined, query);
  }

  createProcedure(body: Types.ProcedureRequest): Observable<Types.ProcedureResponse> {
    return this.pending('POST', `/api/procedures`, body, undefined);
  }

  getProcedure(procedureId: number): Observable<Types.ProcedureResponse> {
    return this.pending(
      'GET',
      `/api/procedures/${encodeURIComponent(procedureId)}`,
      undefined,
      undefined,
    );
  }

  createTracking(body: Types.TrackingRequest): Observable<Types.TrackingResponse> {
    return this.pending('POST', `/api/trackings`, body, undefined);
  }

  updateTrackingStatus(
    trackingId: number,
    body: Types.TrackingStatusUpdate,
  ): Observable<Types.TrackingResponse> {
    return this.pending(
      'PATCH',
      `/api/trackings/${encodeURIComponent(trackingId)}/status`,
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
