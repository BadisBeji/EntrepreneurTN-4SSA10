// Generated from Backend/supplier-service/openapi.yaml. Regenerate with tools/generate-domain-contracts.py.
export type Problem = {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  instance?: string;
};
export type SupplierRequest = {
  projectId: number;
  name: string;
  category?: string;
  contactEmail?: string;
  phone?: string;
  notes?: string;
};
export type SupplierResponse = {
  id?: number;
  projectId?: number;
  name?: string;
  category?: string;
  contactEmail?: string;
  phone?: string;
  notes?: string;
};
export type OrderLineDto = { description?: string; quantity?: number; unitPrice?: number };
export type OrderRequest = {
  projectId: number;
  supplierId: number;
  orderDate?: string;
  lines: Array<OrderLineDto>;
};
export type OrderResponse = {
  id?: number;
  projectId?: number;
  supplierId?: number;
  orderNumber?: string;
  orderDate?: string;
  status?: 'DRAFT' | 'CONFIRMED' | 'DELIVERED' | 'CANCELLED';
  totalAmount?: number;
  lines?: Array<OrderLineDto>;
};
export type OrderStatusUpdate = { status: 'DRAFT' | 'CONFIRMED' | 'DELIVERED' | 'CANCELLED' };
