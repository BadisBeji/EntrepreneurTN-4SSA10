import { inject, Injectable } from '@angular/core';
import { Observable, throwError } from 'rxjs';
import { API_BASE_URL } from '../../../core/config/api-base-url';
import type * as Types from './marketing.types';

@Injectable({ providedIn: 'root' })
export class MarketingApi {
  private readonly base = inject(API_BASE_URL);

  createCompetitor(body: Types.CompetitorRequest): Observable<Types.CompetitorResponse> {
    return this.pending('POST', `/api/competitors`, body, undefined);
  }

  listCompetitors(projectId: number): Observable<Array<Types.CompetitorResponse>> {
    return this.pending(
      'GET',
      `/api/projects/${encodeURIComponent(projectId)}/competitors`,
      undefined,
      undefined,
    );
  }

  addWatchEntry(
    competitorId: number,
    body: Types.WatchEntryRequest,
  ): Observable<Types.WatchEntryResponse> {
    return this.pending(
      'POST',
      `/api/competitors/${encodeURIComponent(competitorId)}/watch-entries`,
      body,
      undefined,
    );
  }

  listWatchEntries(competitorId: number): Observable<Array<Types.WatchEntryResponse>> {
    return this.pending(
      'GET',
      `/api/competitors/${encodeURIComponent(competitorId)}/watch-entries`,
      undefined,
      undefined,
    );
  }

  createCampaign(body: Types.CampaignRequest): Observable<Types.CampaignResponse> {
    return this.pending('POST', `/api/campaigns`, body, undefined);
  }

  listCampaigns(
    projectId: number,
    query?: { status?: 'DRAFT' | 'ACTIVE' | 'DONE' },
  ): Observable<Array<Types.CampaignResponse>> {
    return this.pending(
      'GET',
      `/api/projects/${encodeURIComponent(projectId)}/campaigns`,
      undefined,
      query,
    );
  }

  updateCampaignStatus(
    campaignId: number,
    body: Types.CampaignStatusUpdate,
  ): Observable<Types.CampaignResponse> {
    return this.pending(
      'PATCH',
      `/api/campaigns/${encodeURIComponent(campaignId)}/status`,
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
