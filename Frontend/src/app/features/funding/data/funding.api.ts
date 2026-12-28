import { inject, Injectable } from '@angular/core';
import { Observable, throwError } from 'rxjs';
import { API_BASE_URL } from '../../../core/config/api-base-url';
import type * as Types from './funding.types';

@Injectable({ providedIn: 'root' })
export class FundingApi {
  private readonly base = inject(API_BASE_URL);

  listPrograms(query?: {
    projectType?: 'INDIVIDUEL' | 'SOCIETE' | 'STARTUP';
    kind?: 'GRANT' | 'LOAN' | 'MICROCREDIT' | 'EQUITY' | 'GUARANTEE';
  }): Observable<Array<Types.ProgramResponse>> {
    return this.pending('GET', `/api/funding-programs`, undefined, query);
  }

  createProgram(body: Types.ProgramRequest): Observable<Types.ProgramResponse> {
    return this.pending('POST', `/api/funding-programs`, body, undefined);
  }

  getProgram(programId: number): Observable<Types.ProgramResponse> {
    return this.pending(
      'GET',
      `/api/funding-programs/${encodeURIComponent(programId)}`,
      undefined,
      undefined,
    );
  }

  getEligibility(projectId: number): Observable<Array<Types.EligibilityResponse>> {
    return this.pending(
      'GET',
      `/api/projects/${encodeURIComponent(projectId)}/funding-eligibility`,
      undefined,
      undefined,
    );
  }

  createApplication(body: Types.ApplicationRequest): Observable<Types.ApplicationResponse> {
    return this.pending('POST', `/api/funding-applications`, body, undefined);
  }

  getApplication(applicationId: number): Observable<Types.ApplicationResponse> {
    return this.pending(
      'GET',
      `/api/funding-applications/${encodeURIComponent(applicationId)}`,
      undefined,
      undefined,
    );
  }

  listApplications(
    projectId: number,
    query?: { status?: 'DRAFT' | 'SUBMITTED' | 'ACCEPTED' | 'REJECTED' | 'WITHDRAWN' },
  ): Observable<Array<Types.ApplicationResponse>> {
    return this.pending(
      'GET',
      `/api/projects/${encodeURIComponent(projectId)}/funding-applications`,
      undefined,
      query,
    );
  }

  updateApplicationStatus(
    applicationId: number,
    body: Types.ApplicationStatusUpdate,
  ): Observable<Types.ApplicationResponse> {
    return this.pending(
      'PATCH',
      `/api/funding-applications/${encodeURIComponent(applicationId)}/status`,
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
