import { inject, Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { API_BASE_URL } from '../../../core/config/api-base-url';
import type * as Types from './marketing.types';

@Injectable({ providedIn: 'root' })
export class MarketingApi {
  private readonly http = inject(HttpClient);
  private readonly base = inject(API_BASE_URL);

  createCompetitor(body: Types.CompetitorRequest): Observable<Types.CompetitorResponse> {
    return this.http.post<Types.CompetitorResponse>(`${this.base}/api/competitors`, body);
  }

  listCompetitors(projectId: number): Observable<Array<Types.CompetitorResponse>> {
    return this.http.get<Array<Types.CompetitorResponse>>(
      `${this.base}/api/projects/${encodeURIComponent(projectId)}/competitors`,
    );
  }

  addWatchEntry(
    competitorId: number,
    body: Types.WatchEntryRequest,
  ): Observable<Types.WatchEntryResponse> {
    return this.http.post<Types.WatchEntryResponse>(
      `${this.base}/api/competitors/${encodeURIComponent(competitorId)}/watch-entries`,
      body,
    );
  }

  listWatchEntries(competitorId: number): Observable<Array<Types.WatchEntryResponse>> {
    return this.http.get<Array<Types.WatchEntryResponse>>(
      `${this.base}/api/competitors/${encodeURIComponent(competitorId)}/watch-entries`,
    );
  }

  createCampaign(body: Types.CampaignRequest): Observable<Types.CampaignResponse> {
    return this.http.post<Types.CampaignResponse>(`${this.base}/api/campaigns`, body);
  }

  listCampaigns(
    projectId: number,
    query?: { status?: 'DRAFT' | 'ACTIVE' | 'DONE' },
  ): Observable<Array<Types.CampaignResponse>> {
    const params = query?.status ? new HttpParams().set('status', query.status) : undefined;
    return this.http.get<Array<Types.CampaignResponse>>(
      `${this.base}/api/projects/${encodeURIComponent(projectId)}/campaigns`,
      { params },
    );
  }

  updateCampaignStatus(
    campaignId: number,
    body: Types.CampaignStatusUpdate,
  ): Observable<Types.CampaignResponse> {
    return this.http.patch<Types.CampaignResponse>(
      `${this.base}/api/campaigns/${encodeURIComponent(campaignId)}/status`,
      body,
    );
  }
}
