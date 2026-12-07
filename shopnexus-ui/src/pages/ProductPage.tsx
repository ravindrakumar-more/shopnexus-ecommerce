import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { Star, ShoppingCart, Zap, ChevronLeft, ChevronRight, BadgeCheck, Store, Truck, RefreshCcw, ShieldCheck } from 'lucide-react';
import { productsApi } from '@/services/api';
import { useApp } from '@/state/AppContext';
import type { Product, Review } from '@/types';
import { Price, Rating } from '@/components/ProductCard';

export default function ProductPage() {
  const { id } = useParams<{ id: string }>();
  const { addToCart, notify, user, categoryLabel } = useApp();
  const [posting, setPosting] = useState(false);
  const navigate = useNavigate();
  const [product, setProduct] = useState<Product | null | undefined>(undefined);
  const [reviews, setReviews] = useState<Review[]>([]);
  const [imgIdx, setImgIdx] = useState(0);
  const [qty, setQty] = useState(1);
  const [reviewForm, setReviewForm] = useState({ rating: 5, title: '', comment: '' });

  useEffect(() => {
    setProduct(undefined);
    setImgIdx(0);
    setQty(1);
    if (!id) return;
    productsApi.get(id).then(setProduct);
    productsApi.reviews(id).then(setReviews).catch(() => setReviews([]));
  }, [id]);

  if (product === undefined) {
    return (
      <div className="mx-auto max-w-7xl px-5 py-10">
        <div className="grid gap-8 lg:grid-cols-2">
          <div className="aspect-square animate-pulse rounded-2xl bg-slate-100" />
          <div className="space-y-4">
            <div className="h-8 w-3/4 animate-pulse rounded bg-slate-100" />
            <div className="h-5 w-1/3 animate-pulse rounded bg-slate-100" />
            <div className="h-24 w-full animate-pulse rounded bg-slate-100" />
          </div>
        </div>
      </div>
    );
  }

  if (product === null) {
    return (
      <div className="mx-auto max-w-2xl px-5 py-20 text-center">
        <p className="text-lg font-bold text-slate-800">Product not found</p>
        <button onClick={() => navigate('/')} className="btn-primary mt-4">Back to home</button>
      </div>
    );
  }

  const off = Math.round(((product.mrp - product.price) / product.mrp) * 100);
  const dist = [5, 4, 3, 2, 1].map((s) => Math.max(1, Math.round(product.ratingCount * (s === Math.round(product.rating) ? 0.42 : s >= 4 ? 0.18 : 0.04) / 10) * 10));

  const submitReview = async (e: React.FormEvent) => {
    e.preventDefault();
    if (reviewForm.comment.trim().length < 3) return;
    setPosting(true);
    try {
      const review = await productsApi.addReview(product.id, {
        rating: reviewForm.rating,
        title: reviewForm.title.trim() || undefined,
        comment: reviewForm.comment.trim(),
      });
      setReviews((r) => [review, ...r]);
      setReviewForm({ rating: 5, title: '', comment: '' });
      notify('Thanks! Your review has been posted.');
    } catch (err) {
      notify(err instanceof Error ? err.message : 'Could not post your review', 'error');
    } finally {
      setPosting(false);
    }
  };

  const outOfStock = product.stock <= 0;

  return (
    <div className="mx-auto max-w-7xl px-4 py-5 sm:px-5">
      <nav className="mb-4 flex items-center gap-1 text-sm text-slate-500">
        <Link to="/" className="hover:text-brand-600">Home</Link>
        <ChevronRight size={14} />
        <Link to={`/category/${product.category}`} className="capitalize hover:text-brand-600">{product.categoryLabel ?? categoryLabel(product.category)}</Link>
        <ChevronRight size={14} />
        <span className="truncate text-slate-800">{product.brand}</span>
      </nav>

      <div className="grid gap-8 lg:grid-cols-[minmax(0,42%)_1fr]">
        {/* gallery */}
        <div className="lg:sticky lg:top-32 self-start">
          <div className="card relative overflow-hidden p-4">
            <img src={product.images[imgIdx]} alt={product.title} className="aspect-square w-full rounded-xl object-cover" />
            {off > 0 && (
              <span className="absolute left-6 top-6 rounded-md bg-accent-500 px-2.5 py-1 text-xs font-bold text-white shadow">
                {off}% OFF
              </span>
            )}
            <div className="mt-3 flex items-center justify-center gap-2">
              <button onClick={() => setImgIdx((imgIdx - 1 + product.images.length) % product.images.length)} className="flex h-9 w-9 items-center justify-center rounded-full border border-slate-200 hover:bg-slate-50" aria-label="Previous image">
                <ChevronLeft size={16} />
              </button>
              {product.images.map((im, i) => (
                <button key={im} onClick={() => setImgIdx(i)} className={`h-14 w-14 overflow-hidden rounded-lg border-2 transition ${i === imgIdx ? 'border-brand-500' : 'border-transparent opacity-60 hover:opacity-100'}`}>
                  <img src={im} alt="" className="h-full w-full object-cover" />
                </button>
              ))}
              <button onClick={() => setImgIdx((imgIdx + 1) % product.images.length)} className="flex h-9 w-9 items-center justify-center rounded-full border border-slate-200 hover:bg-slate-50" aria-label="Next image">
                <ChevronRight size={16} />
              </button>
            </div>
          </div>
          <div className="mt-4 grid grid-cols-2 gap-3">
            <button
              onClick={async () => { if (await addToCart(product.id, qty)) notify(`Added ${qty} item${qty > 1 ? 's' : ''} to cart`); }}
              disabled={outOfStock}
              className="btn-outline !py-3 disabled:opacity-50"
            >
              <ShoppingCart size={17} /> Add to cart
            </button>
            <button
              onClick={async () => { if (await addToCart(product.id, qty)) navigate(user ? '/checkout' : '/login?returnTo=/checkout'); }}
              disabled={outOfStock}
              className="btn-accent !py-3 disabled:opacity-50"
            >
              <Zap size={17} /> {outOfStock ? 'Out of stock' : 'Buy now'}
            </button>
          </div>
        </div>

        {/* info */}
        <div>
          <p className="text-sm font-semibold capitalize text-teal-700">{product.brand}</p>
          <h1 className="mt-1 text-xl font-bold leading-snug text-slate-900 sm:text-2xl">{product.title}</h1>
          <div className="mt-2 flex items-center gap-2">
            <span className="flex items-center gap-1 rounded-md bg-teal-600 px-1.5 py-0.5 text-xs font-bold text-white">
              {product.rating.toFixed(1)} <Star size={11} className="fill-white" />
            </span>
            <span className="text-sm text-slate-500">{product.ratingCount.toLocaleString('en-IN')} ratings & {reviews.length} reviews</span>
            {product.badge && <span className="ml-auto rounded-full bg-accent-50 px-2.5 py-1 text-xs font-bold text-accent-600">{product.badge}</span>}
          </div>

          <div className="mt-4 border-t border-slate-100 pt-4">
            <Price price={product.price} mrp={product.mrp} size="lg" />
            <p className="mt-1 text-xs text-slate-500">Inclusive of all taxes · Free delivery above ₹499</p>
            <p className={`mt-2 text-sm font-semibold ${product.stock < 12 ? 'text-rose-600' : 'text-teal-600'}`}>
              {outOfStock ? 'Currently out of stock' : product.stock < 12 ? `Hurry, only ${product.stock} left in stock!` : 'In stock — ships in 24 hours'}
            </p>
          </div>

          <div className="mt-5 grid gap-3 sm:grid-cols-3">
            <Perk icon={<Truck size={17} />} title="Free delivery" sub="Above ₹499" />
            <Perk icon={<RefreshCcw size={17} />} title="7-day returns" sub="Easy policy" />
            <Perk icon={<ShieldCheck size={17} />} title="Warranty" sub="Brand assured" />
          </div>

          <section className="mt-6">
            <h2 className="text-base font-bold text-slate-900">Highlights</h2>
            <ul className="mt-2 space-y-1.5">
              {product.highlights.map((h) => (
                <li key={h} className="flex items-start gap-2 text-sm text-slate-600">
                  <BadgeCheck size={15} className="mt-0.5 shrink-0 text-teal-600" /> {h}
                </li>
              ))}
            </ul>
          </section>

          <section className="mt-6">
            <h2 className="text-base font-bold text-slate-900">Description</h2>
            <p className="mt-2 text-sm leading-relaxed text-slate-600">{product.description}</p>
          </section>

          {/* seller */}
          <div className="mt-6 flex items-center justify-between rounded-xl border border-slate-200 p-4">
            <div className="flex items-center gap-3">
              <span className="flex h-10 w-10 items-center justify-center rounded-full bg-brand-50 text-brand-600"><Store size={18} /></span>
              <div>
                <p className="text-sm font-semibold text-slate-800">{product.brand} Official Store</p>
                <p className="text-xs text-slate-500">7+ years on ShopNexus</p>
              </div>
            </div>
            <div className="flex items-center gap-1 rounded-md bg-teal-50 px-2 py-1 text-xs font-bold text-teal-700">
              4.{(5 + (product.id.length % 5)) % 10}★
            </div>
          </div>

          {/* reviews */}
          <section className="mt-8" id="reviews">
            <h2 className="text-lg font-bold text-slate-900">Ratings & Reviews</h2>
            <div className="mt-3 flex flex-wrap items-center gap-6 rounded-xl bg-slate-50 p-4">
              <div className="text-center">
                <p className="text-3xl font-extrabold text-slate-900">{product.rating.toFixed(1)}<span className="text-base text-slate-400">/5</span></p>
                <Rating value={product.rating} showCount={false} />
                <p className="mt-1 text-xs text-slate-500">{product.ratingCount.toLocaleString('en-IN')} ratings</p>
              </div>
              <div className="flex-1 min-w-[200px] space-y-1">
                {[5, 4, 3, 2, 1].map((s, i) => (
                  <div key={s} className="flex items-center gap-2">
                    <span className="w-4 text-xs text-slate-500">{s}★</span>
                    <div className="h-1.5 flex-1 overflow-hidden rounded-full bg-slate-200">
                      <div className="h-full rounded-full bg-amber-400" style={{ width: `${Math.min(100, (dist[i] / Math.max(...dist)) * 100)}%` }} />
                    </div>
                  </div>
                ))}
              </div>
            </div>

            {/* write review */}
            {user ? (
              <form onSubmit={submitReview} className="card mt-4 space-y-3 p-4">
                <h3 className="text-sm font-bold text-slate-900">Write a review</h3>
                <div className="flex items-center gap-1.5">
                  {[1, 2, 3, 4, 5].map((s) => (
                    <button key={s} type="button" onClick={() => setReviewForm((f) => ({ ...f, rating: s }))} aria-label={`${s} star`}>
                      <Star size={22} className={`transition-colors ${s <= reviewForm.rating ? 'fill-amber-400 text-amber-400' : 'fill-slate-200 text-slate-200 hover:fill-amber-200 hover:text-amber-200'}`} />
                    </button>
                  ))}
                </div>
                <input
                  value={reviewForm.title}
                  onChange={(e) => setReviewForm((f) => ({ ...f, title: e.target.value }))}
                  placeholder="Review title (optional)"
                  className="input-field"
                />
                <textarea
                  value={reviewForm.comment}
                  onChange={(e) => setReviewForm((f) => ({ ...f, comment: e.target.value }))}
                  placeholder="Share your experience with this product…"
                  rows={3}
                  className="input-field resize-none"
                />
                <button type="submit" disabled={posting} className="btn-primary !py-2">{posting ? 'Posting…' : 'Post review'}</button>
              </form>
            ) : (
              <div className="card mt-4 flex items-center justify-between gap-4 p-4">
                <p className="text-sm text-slate-600">Sign in to share your review of this product.</p>
                <Link to="/login" className="btn-primary shrink-0 !px-4 !py-2">Sign in</Link>
              </div>
            )}

            <div className="mt-4 space-y-3">
              {reviews.map((r) => (
                <div key={r.id} className="card p-4">
                  <div className="flex items-center gap-2">
                    <span className="flex items-center gap-0.5 rounded-md bg-teal-600 px-1.5 py-0.5 text-xs font-bold text-white">
                      {r.rating} <Star size={10} className="fill-white" />
                    </span>
                    <span className="text-sm font-semibold text-slate-800">{r.title ?? ''}</span>
                  </div>
                  <p className="mt-2 text-sm leading-relaxed text-slate-600">{r.comment}</p>
                  <p className="mt-2 flex items-center gap-1.5 text-xs text-slate-400">
                    {r.userName}
                    {r.verified && <><BadgeCheck size={12} className="text-teal-600" /> Verified purchase</>}
                    <span>· {new Date(r.date).toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' })}</span>
                  </p>
                </div>
              ))}
            </div>
          </section>
        </div>
      </div>
    </div>
  );
}

function Perk({ icon, title, sub }: { icon: React.ReactNode; title: string; sub: string }) {
  return (
    <div className="flex items-center gap-2.5 rounded-xl border border-slate-100 bg-white p-3">
      <span className="text-teal-600">{icon}</span>
      <span>
        <span className="block text-xs font-bold text-slate-800">{title}</span>
        <span className="block text-[11px] text-slate-500">{sub}</span>
      </span>
    </div>
  );
}
