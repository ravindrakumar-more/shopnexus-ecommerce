export interface Product {
  id: string;
  sku?: string;
  title: string;
  brand: string;
  category: string;
  categoryLabel?: string;
  price: number;
  mrp: number;
  rating: number;
  ratingCount: number;
  stock: number;
  images: string[];
  description: string;
  highlights: string[];
  badge?: string | null;
  active?: boolean;
}

export interface Review {
  id: string;
  productId: string;
  userName: string;
  rating: number;
  title: string | null;
  comment: string;
  date: string;
  verified?: boolean;
}

export interface CartItem {
  productId: string;
  qty: number;
}

export type Role = 'CUSTOMER' | 'ADMIN';

export interface User {
  id: number;
  name: string;
  email: string | null;
  initials: string;
  avatarUrl?: string | null;
  phone?: string | null;
  role: Role;
  status?: string;
  createdAt?: string;
  lastLoginAt?: string | null;
}

export interface Address {
  fullName: string;
  phone: string;
  line1: string;
  line2?: string | null;
  city: string;
  state: string;
  pincode: string;
}

export type OrderStatus =
  | 'pending_payment'
  | 'confirmed'
  | 'packed'
  | 'shipped'
  | 'delivered'
  | 'cancelled'
  | 'payment_failed';

export interface Order {
  id: string;
  userId?: number;
  customerEmail?: string | null;
  items: { productId: string; title: string; price: number; qty: number; image: string | null }[];
  itemsTotal: number;
  deliveryFee: number;
  discount: number;
  total: number;
  currency: string;
  gateway: 'paynexus' | 'cod';
  paymentId: string | null;
  status: OrderStatus;
  placedAt: string;
  address: Address;
  history: { status: OrderStatus; note: string | null; at: string }[];
  cancellable: boolean;
}

export interface Category {
  id: string;
  label: string;
  image: string;
}

export interface ProductQuery {
  search?: string;
  category?: string;
  sort?: 'relevance' | 'price-asc' | 'price-desc' | 'rating' | 'discount' | 'newest';
  minPrice?: number;
  maxPrice?: number;
  minRating?: number;
  page?: number;
  size?: number;
}

export interface Page<T> {
  items: T[];
  total: number;
  page: number;
  size: number;
}

export interface PaymentSession {
  paymentId: string;
  method: 'PAYNEXUS' | 'COD';
  status: string;
  gatewayReference: string | null;
  clientSecret: string | null;
  checkoutUrl: string | null;
  simulated: boolean;
}

export interface InvoiceSummary {
  invoiceNumber: string;
  orderNumber: string;
  userId: number;
  customerName: string;
  customerEmail: string | null;
  total: number;
  currency: string;
  status: 'ISSUED' | 'VOID';
  issuedAt: string;
  voidReason: string | null;
}
