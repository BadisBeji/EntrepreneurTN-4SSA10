// Generated from Backend/marketing-service/openapi.yaml. Regenerate with tools/generate-domain-contracts.py.
export type Problem = {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  instance?: string;
};
export type CompetitorRequest = {
  projectId: number;
  name: string;
  website?: string;
  notes?: string;
};
export type CompetitorResponse = {
  id?: number;
  projectId?: number;
  name?: string;
  website?: string;
  notes?: string;
};
export type WatchEntryRequest = {
  title: string;
  sourceUrl?: string;
  summary?: string;
  observedAt?: string;
};
export type WatchEntryResponse = {
  id?: number;
  competitorId?: number;
  title?: string;
  sourceUrl?: string;
  summary?: string;
  observedAt?: string;
};
export type CampaignRequest = {
  projectId: number;
  channel: 'SOCIAL' | 'EMAIL' | 'EVENT' | 'OTHER';
  objective: string;
  budget?: number;
  startDate?: string;
  endDate?: string;
};
export type CampaignResponse = {
  id?: number;
  projectId?: number;
  channel?: string;
  objective?: string;
  budget?: number;
  startDate?: string;
  endDate?: string;
  status?: 'DRAFT' | 'ACTIVE' | 'DONE';
};
export type CampaignStatusUpdate = { status: 'DRAFT' | 'ACTIVE' | 'DONE' };
