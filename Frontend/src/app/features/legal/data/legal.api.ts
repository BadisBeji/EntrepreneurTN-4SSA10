import { inject, Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { API_BASE_URL } from '../../../core/config/api-base-url';
import type * as Types from './legal.types';

@Injectable({ providedIn: 'root' })
export class LegalApi {
  private readonly http = inject(HttpClient);
  private readonly base = inject(API_BASE_URL);

  listProcedures(query?: { projectType?: string }): Observable<Array<Types.ProcedureResponse>> {
    return this.request('GET', `/api/procedures`, undefined, query);
  }

  createProcedure(body: Types.ProcedureRequest): Observable<Types.ProcedureResponse> {
    return this.request('POST', `/api/procedures`, body, undefined);
  }

  getProcedure(procedureId: number): Observable<Types.ProcedureResponse> {
    return this.request(
      'GET',
      `/api/procedures/${encodeURIComponent(procedureId)}`,
      undefined,
      undefined,
    );
  }

  listTrackings(projectId: number): Observable<Array<Types.TrackingResponse>> {
    return this.request('GET', `/api/trackings`, undefined, { projectId });
  }

  createTracking(body: Types.TrackingRequest): Observable<Types.TrackingResponse> {
    return this.request('POST', `/api/trackings`, body, undefined);
  }

  updateTrackingStatus(
    trackingId: number,
    body: Types.TrackingStatusUpdate,
  ): Observable<Types.TrackingResponse> {
    return this.request(
      'PATCH',
      `/api/trackings/${encodeURIComponent(trackingId)}/status`,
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
