import { Link } from 'react-router-dom';
import { Star, StarHalf } from 'lucide-react';
import type { Product } from '@/types';

export function Price({ price, mrp, size = 'md' }: { price: number; mrp?: number; size?: 'sm' | 'md' | 'lg' }) {
  const off = mrp && mrp > price ? Math.round(((mrp - price) / mrp) * 100) : 0;
  const cls = size === 'lg' ? 'text-2xl' : size === 'sm' ? 'text-sm' : 'text-base';
  return (
    <span className="flex flex-wrap items-baseline gap-1.5">
      <span className={`${cls} font-bold text-slate-900`}>₹{price.toLocaleString('en-IN')}</span>
      {off > 0 && (
        <>
          <span className="text-xs text-slate-400 line-through">₹{mrp!.toLocaleString('en-IN')}</span>
          <span className={`text-xs font-bold ${size === 'lg' ? 'text-sm' : ''} text-teal-600`}>{off}% off</span>
        </>
      )}
    </span>
  );
}

export function Rating({ value, count, showCount = true }: { value: number; count?: number; showCount?: boolean }) {
  const stars = [];
  for (let i = 1; i <= 5; i++) {
    if (value >= i) stars.push(<Star key={i} size={13} className="fill-amber-400 text-amber-400" />);
    else if (value >= i - 0.5) stars.push(<StarHalf key={i} size={13} className="fill-amber-400 text-amber-400" />);
    else stars.push(<Star key={i} size={13} className="fill-slate-200 text-slate-200" />);
  }
  return (
    <span className="flex items-center gap-1.5">
      <span className="flex">{stars}</span>
      {showCount && count != null && <span className="text-xs font-medium text-slate-400">({count.toLocaleString('en-IN')})</span>}
    </span>
  );
}

export function ProductCard({ product }: { product: Product }) {
  const off = Math.round(((product.mrp - product.price) / product.mrp) * 100);
  return (
    <Link
      to={`/product/${product.id}`}
      className="card group flex h-full flex-col overflow-hidden transition-all hover:-translate-y-0.5 hover:shadow-lift animate-fadeIn"
    >
      <div className="relative aspect-square overflow-hidden bg-slate-50">
        <img
          src={product.images[0]}
          alt={product.title}
          loading="lazy"
          className="h-full w-full object-cover transition-transform duration-300 group-hover:scale-105"
        />
        {product.badge && (
          <span className="absolute left-2 top-2 rounded-md bg-accent-500 px-2 py-0.5 text-[10px] font-bold uppercase tracking-wide text-white shadow">
            {product.badge}
          </span>
        )}
        {product.stock < 12 && (
          <span className="absolute bottom-2 left-2 rounded-md bg-rose-600/90 px-2 py-0.5 text-[10px] font-bold text-white">
            Only {product.stock} left
          </span>
        )}
      </div>
      <div className="flex flex-1 flex-col gap-1.5 p-3">
        <p className="text-xs font-semibold capitalize text-teal-700">{product.brand}</p>
        <h3 className="line-clamp-2 text-sm leading-snug text-slate-800 group-hover:text-brand-600">{product.title}</h3>
        <Rating value={product.rating} count={product.ratingCount} />
        <div className="mt-auto pt-1">
          <Price price={product.price} mrp={product.mrp} />
        </div>
      </div>
    </Link>
  );
}

export function ProductCardSkeleton() {
  return (
    <div className="card flex h-full flex-col overflow-hidden">
      <div className="aspect-square bg-slate-100 animate-pulse" />
      <div className="space-y-2 p-3">
        <div className="h-3 w-16 rounded bg-slate-100" />
        <div className="h-3.5 w-full rounded bg-slate-100" />
        <div className="h-3.5 w-2/3 rounded bg-slate-100" />
        <div className="h-4 w-24 rounded bg-slate-100" />
      </div>
    </div>
  );
}
