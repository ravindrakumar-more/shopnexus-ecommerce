import { appConfig } from '@/config/appConfig';
import type { Product, ProductQuery } from '@/types';
import { DUMMY_CATALOG } from './dummyCatalog';

export interface ProductPage {
  items: Product[];
  total: number;
  source: 'dummy' | 'live';
}

export class ApiError extends Error {}

function normalizeQuery(q: ProductQuery): string {
  const p = new URLSearchParams();
  if (q.search) p.set('q', q.search);
  if (q.category && q.category !== 'all') p.set('category', q.category);
  return p.toString();
}

/* ---------------- live providers ---------------- */

interface DummyJsonProduct {
  id: number;
  title: string;
  brand?: string;
  category: string;
  price: number;
  discountPercentage: number;
  rating: number;
  stock: number;
  thumbnail: string;
  images: string[];
  description: string;
  tags?: string[];
}

function toProduct(dp: DummyJsonProduct): Product {
  const price = Math.round(dp.price * 83); // convert USD sample prices to INR-ish display
  const mrp = Math.round(price / (1 - Math.min(dp.discountPercentage, 60) / 100));
  return {
    id: `dj-${dp.id}`,
    title: dp.title,
    brand: dp.brand || dp.category,
    category: dp.category,
    price,
    mrp,
    rating: dp.rating,
    ratingCount: 120 + ((dp.id * 137) % 2400),
    stock: dp.stock,
    images: dp.images?.length ? dp.images : [dp.thumbnail],
    description: dp.description,
    highlights: dp.tags?.slice(0, 5) ?? [],
    badge: dp.discountPercentage > 15 ? 'Deal of the Day' : undefined,
  };
}

async function fetchJson(url: string): Promise<unknown> {
  const ctrl = new AbortController();
  const t = setTimeout(() => ctrl.abort(), appConfig.api.timeoutMs);
  try {
    const res = await fetch(url, { signal: ctrl.signal });
    if (!res.ok) throw new ApiError(`Provider responded ${res.status}`);
    return await res.json();
  } finally {
    clearTimeout(t);
  }
}

async function fetchLiveProducts(query: ProductQuery): Promise<ProductPage> {
  const base = appConfig.api.baseUrl;
  const qs = normalizeQuery(query);
  const url = query.category && query.category !== 'all' && !query.search
    ? `${base}/products/category/${encodeURIComponent(query.category)}`
    : `${base}/products/search${qs ? `?${qs}&` : '?'}limit=40`;
  const data = (await fetchJson(url)) as { products?: DummyJsonProduct[] };
  const items = (data.products ?? []).map(toProduct);
  return { items: applyClientFilters(items, query), total: items.length, source: 'live' };
}

function applyClientFilters(items: Product[], q: ProductQuery): Product[] {
  let out = items;
  if (q.minPrice != null) out = out.filter((p) => p.price >= q.minPrice!);
  if (q.maxPrice != null) out = out.filter((p) => p.price <= q.maxPrice!);
  if (q.minRating != null) out = out.filter((p) => p.rating >= q.minRating!);
  switch (q.sort) {
    case 'price-asc': out = [...out].sort((a, b) => a.price - b.price); break;
    case 'price-desc': out = [...out].sort((a, b) => b.price - a.price); break;
    case 'rating': out = [...out].sort((a, b) => b.rating - a.rating); break;
    case 'discount': out = [...out].sort((a, b) => (b.mrp - b.price) / b.mrp - (a.mrp - a.price) / a.mrp); break;
    default: break;
  }
  return out;
}

/* ---------------- public API ---------------- */

function delay<T>(value: T, ms = 220): Promise<T> {
  return new Promise((r) => setTimeout(() => r(value), ms));
}

export const productsApi = {
  async list(query: ProductQuery = {}): Promise<ProductPage> {
    if (appConfig.flags.dummyData) {
      return delay(DUMMY_CATALOG.query(query));
    }
    return fetchLiveProducts(query);
  },

  async get(id: string): Promise<Product | null> {
    if (appConfig.flags.dummyData) {
      return delay(DUMMY_CATALOG.get(id));
    }
    try {
      const raw = String(id).replace(/^dj-/, '');
      const dp = (await fetchJson(`${appConfig.api.baseUrl}/products/${raw}`)) as DummyJsonProduct;
      return toProduct(dp);
    } catch {
      return null;
    }
  },

  async categories(): Promise<{ id: string; label: string; image: string }[]> {
    if (appConfig.flags.dummyData) {
      return delay(DUMMY_CATALOG.categories(), 120);
    }
    try {
      const cats = (await fetchJson(`${appConfig.api.baseUrl}/products/category-list`)) as string[];
      return cats.map((c) => ({ id: c, label: c, image: '' }));
    } catch {
      return [];
    }
  },

  async reviews(productId: string): Promise<import('@/types').Review[]> {
    if (appConfig.flags.dummyData) {
      return delay(DUMMY_CATALOG.reviewsFor(productId), 150);
    }
    return [];
  },
};
