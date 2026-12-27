// Generated from Backend/funding-service/openapi.yaml. Regenerate with tools/generate-domain-contracts.py.
export type Problem = {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  instance?: string;
};
export type ProgramRequest = {
  name: string;
  organization: string;
  kind: 'GRANT' | 'LOAN' | 'MICROCREDIT' | 'EQUITY' | 'GUARANTEE';
  minAmount?: number;
  maxAmount?: number;
  eligibleProjectTypes: Array<'INDIVIDUEL' | 'SOCIETE' | 'STARTUP'>;
  description?: string;
  infoUrl?: string;
};
export type ProgramResponse = {
  id?: number;
  name?: string;
  organization?: string;
  kind?: 'GRANT' | 'LOAN' | 'MICROCREDIT' | 'EQUITY' | 'GUARANTEE';
  minAmount?: number | null;
  maxAmount?: number | null;
  eligibleProjectTypes?: Array<'INDIVIDUEL' | 'SOCIETE' | 'STARTUP'>;
  description?: string | null;
  infoUrl?: string | null;
  toVerify?: boolean;
};
export type EligibilityResponse = {
  program?: ProgramResponse;
  reason?: string;
  alreadyApplied?: boolean;
};
export type ApplicationRequest = {
  projectId: number;
  programId: number;
  requestedAmount: number;
  notes?: string;
};
export type ApplicationResponse = {
  id?: number;
  projectId?: number;
  programId?: number;
  programName?: string;
  requestedAmount?: number;
  grantedAmount?: number | null;
  status?: 'DRAFT' | 'SUBMITTED' | 'ACCEPTED' | 'REJECTED' | 'WITHDRAWN';
  notes?: string | null;
  submittedAt?: string | null;
  decidedAt?: string | null;
  createdAt?: string;
};
export type ApplicationStatusUpdate = {
  status: 'DRAFT' | 'SUBMITTED' | 'ACCEPTED' | 'REJECTED' | 'WITHDRAWN';
  grantedAmount?: number;
};
