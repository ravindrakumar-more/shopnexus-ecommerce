import { useEffect, useMemo, useState } from 'react';
import { useParams, useSearchParams } from 'react-router-dom';
import { SlidersHorizontal, X } from 'lucide-react';
import { productsApi } from '@/services/api';
import { useApp } from '@/state/AppContext';
import type { Product, ProductQuery } from '@/types';
import { ProductCard, ProductCardSkeleton } from '@/components/ProductCard';

const SORTS: { id: NonNullable<ProductQuery['sort']>; label: string }[] = [
  { id: 'relevance', label: 'Popularity' },
  { id: 'price-asc', label: 'Price: Low to High' },
  { id: 'price-desc', label: 'Price: High to Low' },
  { id: 'rating', label: 'Customer Rating' },
  { id: 'discount', label: 'Discount' },
];

export default function ListingPage() {
  const { category } = useParams<{ category?: string }>();
  const [params, setParams] = useSearchParams();
  const searchQ = params.get('q') ?? '';
  const sort = (params.get('sort') as ProductQuery['sort']) ?? 'relevance';
  const minRating = params.get('rating') ? Number(params.get('rating')) : undefined;
  const maxPrice = params.get('maxPrice') ? Number(params.get('maxPrice')) : undefined;

  const { categoryLabel } = useApp();
  const [items, setItems] = useState<Product[] | null>(null);
  const [filtersOpen, setFiltersOpen] = useState(false);

  const query = useMemo<ProductQuery>(() => ({
    search: searchQ || undefined,
    category: category ?? 'all',
    sort,
    minRating,
    maxPrice,
  }), [searchQ, category, sort, minRating, maxPrice]);

  useEffect(() => {
    let alive = true;
    setItems(null);
    productsApi.list(query).then((r) => alive && setItems(r.items)).catch(() => alive && setItems([]));
    return () => { alive = false; };
  }, [query]);

  const title = searchQ
    ? `Results for "${searchQ}"`
    : category
      ? categoryLabel(category)
      : 'All products';

  const setParam = (key: string, value?: string) => {
    const next = new URLSearchParams(params);
    if (value == null || value === '') next.delete(key);
    else next.set(key, value);
    setParams(next);
  };

  const filterBody = (
    <div className="space-y-6">
      <div>
        <h3 className="text-sm font-bold text-slate-900">Sort by</h3>
        <div className="mt-2 space-y-1.5">
          {SORTS.map((s) => (
            <label key={s.id} className="flex cursor-pointer items-center gap-2 text-sm text-slate-600 hover:text-brand-600">
              <input
                type="radio"
                name="sort"
                checked={(sort ?? 'relevance') === s.id}
                onChange={() => setParam('sort', s.id === 'relevance' ? undefined : s.id)}
                className="accent-brand-500"
              />
              {s.label}
            </label>
          ))}
        </div>
      </div>
      <div>
        <h3 className="text-sm font-bold text-slate-900">Customer rating</h3>
        <div className="mt-2 space-y-1.5">
          {[4, 3].map((r) => (
            <label key={r} className="flex cursor-pointer items-center gap-2 text-sm text-slate-600 hover:text-brand-600">
              <input
                type="radio"
                name="rating"
                checked={minRating === r}
                onChange={() => setParam('rating', minRating === r ? undefined : String(r))}
                className="accent-brand-500"
              />
              {r}★ &amp; above
            </label>
          ))}
        </div>
      </div>
      <div>
        <h3 className="text-sm font-bold text-slate-900">Max price</h3>
        <div className="mt-2 space-y-1.5">
          {[1500, 5000, 15000, 50000].map((v) => (
            <label key={v} className="flex cursor-pointer items-center gap-2 text-sm text-slate-600 hover:text-brand-600">
              <input
                type="radio"
                name="maxPrice"
                checked={maxPrice === v}
                onChange={() => setParam('maxPrice', maxPrice === v ? undefined : String(v))}
                className="accent-brand-500"
              />
              ₹{v.toLocaleString('en-IN')}
            </label>
          ))}
        </div>
      </div>
    </div>
  );

  return (
    <div className="mx-auto max-w-7xl px-4 py-5 sm:px-5">
      <div className="flex items-center justify-between gap-4">
        <div>
          <h1 className="text-xl font-bold text-slate-900 capitalize sm:text-2xl">{title}</h1>
          <p className="mt-0.5 text-sm text-slate-500">
            {items === null ? 'Loading products…' : `${items.length} product${items.length === 1 ? '' : 's'} found`}
          </p>
        </div>
        <button onClick={() => setFiltersOpen(true)} className="btn-outline !px-3 !py-2 lg:hidden">
          <SlidersHorizontal size={15} /> Filters
        </button>
      </div>

      <div className="mt-5 flex gap-6">
        <aside className="hidden w-56 shrink-0 self-start rounded-xl bg-white p-5 shadow-card lg:block">
          {filterBody}
        </aside>

        <div className="flex-1">
          <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 sm:gap-4 xl:grid-cols-4">
            {items === null
              ? Array.from({ length: 8 }).map((_, i) => <ProductCardSkeleton key={i} />)
              : items.map((p) => <ProductCard key={p.id} product={p} />)}
          </div>
          {items !== null && items.length === 0 && (
            <div className="card mt-6 p-10 text-center">
              <p className="text-lg font-semibold text-slate-800">No products found</p>
              <p className="mt-1 text-sm text-slate-500">Try removing some filters or searching for something else.</p>
            </div>
          )}
        </div>
      </div>

      {/* mobile filter drawer */}
      {filtersOpen && (
        <div className="fixed inset-0 z-50 lg:hidden">
          <div className="absolute inset-0 bg-slate-900/40" onClick={() => setFiltersOpen(false)} />
          <div className="absolute inset-y-0 right-0 w-80 max-w-full overflow-y-auto bg-white p-5 shadow-lift animate-slideIn">
            <div className="mb-4 flex items-center justify-between">
              <h2 className="text-base font-bold">Filters</h2>
              <button onClick={() => setFiltersOpen(false)} className="rounded-lg p-1.5 hover:bg-slate-100"><X size={18} /></button>
            </div>
            {filterBody}
            <button onClick={() => setFiltersOpen(false)} className="btn-primary mt-6 w-full">Show results</button>
          </div>
        </div>
      )}
    </div>
  );
}
