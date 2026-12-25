// Generated from Backend/finance-service/openapi.yaml. Regenerate with tools/generate-domain-contracts.py.
export type Problem = {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  instance?: string;
};
export type InvoiceLineDto = {
  description?: string;
  quantity?: number;
  unitPrice?: number;
  vatRate?: number;
};
export type InvoiceRequest = {
  projectId: number;
  clientName: string;
  issueDate: string;
  dueDate?: string;
  lines: Array<InvoiceLineDto>;
};
export type InvoiceResponse = {
  id?: number;
  projectId?: number;
  number?: string;
  clientName?: string;
  issueDate?: string;
  dueDate?: string;
  status?: 'DRAFT' | 'SENT' | 'PAID' | 'OVERDUE' | 'CANCELLED';
  totalAmount?: number;
  lines?: Array<InvoiceLineDto>;
};
export type InvoiceStatusUpdate = { status: 'DRAFT' | 'SENT' | 'PAID' | 'OVERDUE' | 'CANCELLED' };
export type TransactionRequest = {
  projectId: number;
  type: 'INCOME' | 'EXPENSE';
  category?: string;
  amount: number;
  date: string;
  description?: string;
};
export type TransactionResponse = {
  id?: number;
  projectId?: number;
  type?: string;
  category?: string;
  amount?: number;
  date?: string;
  description?: string;
};
export type SummaryResponse = { totalIncome?: number; totalExpense?: number; balance?: number };
export type ContributionRequest = {
  projectId: number;
  contributorName: string;
  amount: number;
  contributionDate: string;
  kind: 'CASH' | 'IN_KIND';
};
export type ContributionResponse = {
  id?: number;
  projectId?: number;
  contributorName?: string;
  amount?: number;
  contributionDate?: string;
  kind?: string;
};
export type CapitalResponse = {
  projectId?: number;
  totalCapital?: number;
  contributions?: Array<ContributionResponse>;
};
