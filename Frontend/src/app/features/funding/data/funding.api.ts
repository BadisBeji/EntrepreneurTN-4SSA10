import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE_URL } from '../../../core/config/api-base-url';
import type * as Types from './funding.types';

@Injectable({ providedIn: 'root' })
export class FundingApi {
  private readonly base = inject(API_BASE_URL);
  private readonly http = inject(HttpClient);
  listPrograms(query?: {
    projectType?: 'INDIVIDUEL' | 'SOCIETE' | 'STARTUP';
    kind?: Types.ProgramRequest['kind'];
  }): Observable<Types.ProgramResponse[]> {
    return this.request('GET', '/api/funding-programs', undefined, query);
  }
  createProgram(body: Types.ProgramRequest): Observable<Types.ProgramResponse> {
    return this.request('POST', '/api/funding-programs', body);
  }
  getProgram(id: number): Observable<Types.ProgramResponse> {
    return this.request('GET', '/api/funding-programs/' + encodeURIComponent(id));
  }
  getEligibility(id: number): Observable<Types.EligibilityResponse[]> {
    return this.request('GET', '/api/projects/' + encodeURIComponent(id) + '/funding-eligibility');
  }
  createApplication(body: Types.ApplicationRequest): Observable<Types.ApplicationResponse> {
    return this.request('POST', '/api/funding-applications', body);
  }
  getApplication(id: number): Observable<Types.ApplicationResponse> {
    return this.request('GET', '/api/funding-applications/' + encodeURIComponent(id));
  }
  listApplications(
    id: number,
    query?: { status?: Types.ApplicationStatusUpdate['status'] },
  ): Observable<Types.ApplicationResponse[]> {
    return this.request(
      'GET',
      '/api/projects/' + encodeURIComponent(id) + '/funding-applications',
      undefined,
      query,
    );
  }
  updateApplicationStatus(
    id: number,
    body: Types.ApplicationStatusUpdate,
  ): Observable<Types.ApplicationResponse> {
    return this.request(
      'PATCH',
      '/api/funding-applications/' + encodeURIComponent(id) + '/status',
      body,
    );
  }
  private request<T>(method: string, path: string, body?: unknown, query?: object): Observable<T> {
    let params = new HttpParams();
    for (const [key, value] of Object.entries(query ?? {})) {
      if (value != null && value !== '') params = params.set(key, String(value));
    }
    return this.http.request<T>(method, this.base + path, { body, params });
  }
}
