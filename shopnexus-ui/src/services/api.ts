import type {
  Address, Category, InvoiceSummary, Order, OrderStatus, Page, PaymentSession, Product, ProductQuery, Review, Role, User,
} from '@/types';
import { api, downloadFile } from './http';

export { ApiError } from './http';

const qs = (params: Record<string, string | number | undefined | null>) => {
  const p = new URLSearchParams();
  Object.entries(params).forEach(([k, v]) => {
    if (v !== undefined && v !== null && v !== '') p.set(k, String(v));
  });
  const s = p.toString();
  return s ? `?${s}` : '';
};

/* ---------------- catalog (public) ---------------- */

export const productsApi = {
  list(q: ProductQuery = {}): Promise<Page<Product>> {
    return api<Page<Product>>(`/api/products${qs({
      q: q.search,
      category: q.category && q.category !== 'all' ? q.category : undefined,
      sort: q.sort,
      minPrice: q.minPrice,
      maxPrice: q.maxPrice,
      minRating: q.minRating,
      page: q.page,
      size: q.size ?? 48,
    })}`, { auth: false });
  },

  async get(id: string): Promise<Product | null> {
    try {
      return await api<Product>(`/api/products/${encodeURIComponent(id)}`, { auth: false });
    } catch {
      return null;
    }
  },

  categories(): Promise<Category[]> {
    return api<Category[]>('/api/categories', { auth: false });
  },

  async reviews(productId: string): Promise<Review[]> {
    const page = await api<Page<Review>>(`/api/products/${encodeURIComponent(productId)}/reviews?size=20`, { auth: false });
    return page.items;
  },

  addReview(productId: string, review: { rating: number; title?: string; comment: string }): Promise<Review> {
    return api<Review>(`/api/products/${encodeURIComponent(productId)}/reviews`, { method: 'POST', body: review });
  },
};

/* ---------------- account ---------------- */

export const meApi = {
  get: () => api<User>('/api/me'),
  syncProfile: (p: { name?: string; email?: string; picture?: string }) => api<User>('/api/me', { method: 'PUT', body: p }),
};

/* ---------------- cart ---------------- */

export interface CartView { items: { productId: string; qty: number }[]; count: number }

export const cartApi = {
  get: () => api<CartView>('/api/cart'),
  add: (productId: string, qty: number) => api<CartView>('/api/cart/items', { method: 'POST', body: { productId, qty } }),
  setQty: (productId: string, qty: number) => api<CartView>(`/api/cart/items/${productId}`, { method: 'PUT', body: { qty } }),
  remove: (productId: string) => api<CartView>(`/api/cart/items/${productId}`, { method: 'DELETE' }),
  clear: () => api<void>('/api/cart', { method: 'DELETE' }),
  merge: (items: { productId: string; qty: number }[]) => api<CartView>('/api/cart/merge', { method: 'POST', body: { items } }),
};

/* ---------------- orders, payments, invoices ---------------- */

export interface CheckoutResponse { order: Order; payment: PaymentSession }
export interface PaymentStatus { paymentId: string; orderNumber: string; method: string; status: string; failureReason: string | null }

export const ordersApi = {
  checkout: (address: Address, paymentMethod: 'PAYNEXUS' | 'COD') =>
    api<CheckoutResponse>('/api/orders', { method: 'POST', body: { address, paymentMethod } }),
  list: (page = 0) => api<Page<Order>>(`/api/orders?page=${page}&size=20`),
  get: (orderNumber: string) => api<Order>(`/api/orders/${orderNumber}`),
  cancel: (orderNumber: string, reason?: string) =>
    api<Order>(`/api/orders/${orderNumber}/cancel`, { method: 'POST', body: { reason } }),
};

export const paymentsApi = {
  confirm: (paymentId: string, simulateApproval?: boolean) =>
    api<PaymentStatus>(`/api/payments/${paymentId}/confirm`, { method: 'POST', body: { simulateApproval } }),
  status: (paymentId: string) => api<PaymentStatus>(`/api/payments/${paymentId}`),
  callback: (p: { sessionId: string; paymentId: string; orderId: string; status: string; signature: string }) =>
    api<PaymentStatus>('/api/payments/paynexus/callback', { method: 'POST', body: p }),
};

export const invoicesApi = {
  async forOrder(orderNumber: string): Promise<InvoiceSummary | null> {
    try {
      return await api<InvoiceSummary>(`/api/invoices/by-order/${orderNumber}`);
    } catch {
      return null;
    }
  },
  download: (orderNumber: string, invoiceNumber: string) =>
    downloadFile(`/api/invoices/by-order/${orderNumber}/pdf`, `${invoiceNumber}.pdf`),
};

/* ---------------- admin ---------------- */

export interface StockLevel { productId: number; onHand: number; reserved: number; available: number; reorderLevel: number }
export interface DashboardData {
  orders: {
    totalOrders: number;
    revenue: number;
    byStatus: Record<string, number>;
    daily: { day: string; orders: number; revenue: number }[];
  };
  users: number;
  activeProducts: number;
  invoicesIssued: number;
  failedNotifications: number;
  lowStock: StockLevel[];
}
export interface AdminPayment {
  paymentId: string; orderNumber: string; userId: number; method: string; status: string; amount: number;
  currency: string; gatewayRef: string | null; failureReason: string | null; customerEmail: string | null;
  createdAt: string; updatedAt: string;
}
export interface AdminNotification {
  id: number; template: string; recipientEmail: string; subject: string; status: string; provider: string;
  providerMessageId: string | null; error: string | null; referenceType: string; referenceId: string;
  createdAt: string; sentAt: string | null;
}

export const adminApi = {
  dashboard: () => api<DashboardData>('/api/admin/dashboard'),
  orders: (status?: string, q?: string, page = 0) => api<Page<Order>>(`/api/admin/orders${qs({ status, q, page, size: 20 })}`),
  order: (orderNumber: string) => api<Order>(`/api/admin/orders/${orderNumber}`),
  setOrderStatus: (orderNumber: string, status: string, note?: string) =>
    api<Order>(`/api/admin/orders/${orderNumber}/status`, { method: 'PATCH', body: { status: status.toUpperCase(), note } }),
  products: (q?: string, page = 0) => api<Page<Product>>(`/api/admin/products${qs({ q, page, size: 50 })}`),
  setProductActive: (id: string, active: boolean) =>
    active ? api<void>(`/api/admin/products/${id}/activate`, { method: 'POST' }) : api<void>(`/api/admin/products/${id}`, { method: 'DELETE' }),
  inventory: () => api<StockLevel[]>('/api/admin/inventory'),
  setStock: (productId: number, onHand: number, reorderLevel?: number) =>
    api<StockLevel>(`/api/admin/inventory/${productId}`, { method: 'PUT', body: { onHand, reorderLevel } }),
  users: (q?: string, page = 0) => api<Page<User>>(`/api/admin/users${qs({ q, page, size: 20 })}`),
  setRole: (id: number, role: Role) => api<User>(`/api/admin/users/${id}/role`, { method: 'PATCH', body: { role } }),
  payments: (status?: string, page = 0) => api<Page<AdminPayment>>(`/api/admin/payments${qs({ status, page, size: 20 })}`),
  invoices: (q?: string, page = 0) => api<Page<InvoiceSummary>>(`/api/admin/invoices${qs({ q, page, size: 20 })}`),
  downloadInvoice: (invoiceNumber: string) => downloadFile(`/api/admin/invoices/${invoiceNumber}/pdf`, `${invoiceNumber}.pdf`),
  notifications: (status?: string, page = 0) => api<Page<AdminNotification>>(`/api/admin/notifications${qs({ status, page, size: 20 })}`),
};

/** Mirrors the backend state machine (OrderStatus.next()). */
export const NEXT_STATUSES: Record<OrderStatus, OrderStatus[]> = {
  pending_payment: ['confirmed', 'payment_failed', 'cancelled'],
  confirmed: ['packed', 'cancelled'],
  packed: ['shipped', 'cancelled'],
  shipped: ['delivered'],
  delivered: [],
  cancelled: [],
  payment_failed: [],
};

export const STATUS_LABEL: Record<OrderStatus, string> = {
  pending_payment: 'Awaiting payment',
  confirmed: 'Confirmed',
  packed: 'Packed',
  shipped: 'Shipped',
  delivered: 'Delivered',
  cancelled: 'Cancelled',
  payment_failed: 'Payment failed',
};
