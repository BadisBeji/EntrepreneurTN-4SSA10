// Generated from Backend/legal-service/openapi.yaml. Regenerate with tools/generate-domain-contracts.py.
export type Problem = {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  instance?: string;
};
export type DocumentDto = { name?: string; mandatory?: boolean };
export type ProcedureRequest = {
  title: string;
  description?: string;
  authority: string;
  projectType: string;
  estimatedDays?: number;
  documents?: Array<DocumentDto>;
};
export type ProcedureResponse = {
  id?: number;
  title?: string;
  description?: string;
  authority?: string;
  projectType?: string;
  estimatedDays?: number;
  documents?: Array<DocumentDto>;
};
export type TrackingRequest = { projectId: number; procedureId: number };
export type TrackingResponse = {
  id?: number;
  projectId?: number;
  procedureId?: number;
  status?: 'NOT_STARTED' | 'IN_PROGRESS' | 'COMPLETED';
  startedAt?: string;
  completedAt?: string;
};
export type TrackingStatusUpdate = { status: 'NOT_STARTED' | 'IN_PROGRESS' | 'COMPLETED' };
