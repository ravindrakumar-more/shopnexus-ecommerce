export interface Product {
  id: string;
  title: string;
  brand: string;
  category: string;
  price: number;
  mrp: number;
  rating: number;
  ratingCount: number;
  stock: number;
  images: string[];
  description: string;
  highlights: string[];
  badge?: string;
}

export interface Review {
  id: string;
  productId: string;
  userName: string;
  rating: number;
  title: string;
  comment: string;
  date: string;
  verified?: boolean;
}

export interface CartItem {
  productId: string;
  qty: number;
}

export interface User {
  id: string;
  name: string;
  email: string;
  initials: string;
}

export interface Address {
  fullName: string;
  phone: string;
  line1: string;
  city: string;
  state: string;
  pincode: string;
}

export type OrderStatus = 'confirmed' | 'packed' | 'shipped' | 'delivered';

export interface Order {
  id: string;
  items: { productId: string; title: string; price: number; qty: number; image: string }[];
  itemsTotal: number;
  deliveryFee: number;
  discount: number;
  total: number;
  gateway: string;
  paymentId: string;
  status: OrderStatus;
  placedAt: string;
  address: Address;
}

export interface Category {
  id: string;
  label: string;
  image: string;
}

export interface ProductQuery {
  search?: string;
  category?: string;
  sort?: 'relevance' | 'price-asc' | 'price-desc' | 'rating' | 'discount';
  minPrice?: number;
  maxPrice?: number;
  minRating?: number;
}
