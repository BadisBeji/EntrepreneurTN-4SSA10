// Types du contrat Backend/supplier-service/openapi.yaml (identifiants MongoDB : texte).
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
  id: string;
  projectId: number;
  name: string;
  category?: string | null;
  contactEmail?: string | null;
  phone?: string | null;
  notes?: string | null;
};
export type OrderLineDto = { description: string; quantity: number; unitPrice: number };
export type OrderRequest = {
  projectId: number;
  supplierId: string;
  orderDate?: string;
  lines: Array<OrderLineDto>;
};
export type OrderStatus = 'DRAFT' | 'CONFIRMED' | 'DELIVERED' | 'CANCELLED';
export type OrderResponse = {
  id: string;
  projectId: number;
  supplierId: string;
  orderNumber: string;
  orderDate: string;
  status: OrderStatus;
  totalAmount: number;
  lines: Array<OrderLineDto>;
};
export type OrderStatusUpdate = { status: OrderStatus };
