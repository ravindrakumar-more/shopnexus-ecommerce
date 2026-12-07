import { useEffect, useMemo, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Minus, Plus, Trash2, ShieldCheck, Tag, ChevronRight } from 'lucide-react';
import { productsApi } from '@/services/api';
import { useApp } from '@/state/AppContext';
import { appConfig } from '@/config/appConfig';
import type { Product } from '@/types';
import { Price } from '@/components/ProductCard';

const COUPONS: Record<string, { off: number; label: string }> = {
  NEXUS10: { off: 0.1, label: '10% off (max ₹500)' },
  BIGSAVE: { off: 0.15, label: '15% off (max ₹1000)' },
};

export default function CartPage() {
  const { cart, setQty, removeFromCart, cartCount, user, notify } = useApp();
  const navigate = useNavigate();
  const [products, setProducts] = useState<Map<string, Product>>(new Map());
  const [coupon, setCoupon] = useState('');
  const [applied, setApplied] = useState<string | null>(null);

  useEffect(() => {
    let alive = true;
    Promise.all(cart.map((ci) => productsApi.get(ci.productId))).then((ps) => {
      if (!alive) return;
      const m = new Map<string, Product>();
      ps.forEach((p) => p && m.set(p.id, p));
      setProducts(m);
    });
    return () => { alive = false; };
  }, [cart]);

  const lines = cart
    .map((ci) => ({ ci, p: products.get(ci.productId) }))
    .filter((x): x is { ci: { productId: string; qty: number }; p: Product } => x.p !== undefined);

  const itemsTotal = lines.reduce((s, l) => s + l.p.price * l.ci.qty, 0);
  const mrpTotal = lines.reduce((s, l) => s + l.p.mrp * l.ci.qty, 0);
  const deliveryFee = itemsTotal === 0 || itemsTotal >= appConfig.commerce.freeDeliveryThreshold ? 0 : appConfig.commerce.deliveryFee;
  const couponOff = applied && itemsTotal > 0 ? Math.min(COUPONS[applied].off * itemsTotal, applied === 'NEXUS10' ? 500 : 1000) : 0;
  const total = Math.max(0, itemsTotal + deliveryFee - couponOff);

  const applyCoupon = () => {
    const code = coupon.trim().toUpperCase();
    if (COUPONS[code]) {
      setApplied(code);
      notify(`Coupon ${code} applied — ${COUPONS[code].label}`);
    } else {
      notify('Invalid coupon code. Try NEXUS10 or BIGSAVE.', 'error');
    }
    setCoupon('');
  };

  if (!user) {
    return (
      <div className="mx-auto max-w-md px-5 py-20 text-center">
        <h1 className="text-xl font-bold text-slate-900">Sign in to see your cart</h1>
        <p className="mt-2 text-sm text-slate-500">Your cart items are saved to your account.</p>
        <button onClick={() => navigate('/login')} className="btn-primary mt-5">Sign in</button>
      </div>
    );
  }

  if (cartCount === 0) {
    return (
      <div className="mx-auto max-w-md px-5 py-20 text-center">
        <span className="mx-auto flex h-16 w-16 items-center justify-center rounded-full bg-slate-100"><Trash2 size={26} className="text-slate-400" /></span>
        <h1 className="mt-4 text-xl font-bold text-slate-900">Your cart is empty</h1>
        <p className="mt-2 text-sm text-slate-500">Explore deals across electronics, fashion, beauty and more.</p>
        <Link to="/search" className="btn-primary mt-5">Start shopping</Link>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-7xl px-4 py-5 sm:px-5">
      <h1 className="text-xl font-bold text-slate-900">Shopping Cart <span className="text-sm font-medium text-slate-500">({cartCount} items)</span></h1>
      <div className="mt-5 grid gap-6 lg:grid-cols-[1fr_360px]">
        <div className="space-y-3">
          {lines.map(({ ci, p }) => (
            <div key={ci.productId} className="card flex gap-4 p-4">
              <Link to={`/product/${p.id}`} className="h-24 w-24 shrink-0 overflow-hidden rounded-lg bg-slate-50">
                <img src={p.images[0]} alt={p.title} className="h-full w-full object-cover" />
              </Link>
              <div className="flex flex-1 flex-col">
                <Link to={`/product/${p.id}`} className="line-clamp-2 text-sm font-medium text-slate-800 hover:text-brand-600">{p.title}</Link>
                <p className="mt-0.5 text-xs capitalize text-teal-700">{p.brand}</p>
                <div className="mt-auto flex flex-wrap items-center justify-between gap-3 pt-2">
                  <div className="flex items-center gap-2">
                    <span className="flex items-center rounded-lg border border-slate-200">
                      <button onClick={() => setQty(ci.productId, ci.qty - 1)} className="p-2 text-slate-500 hover:text-brand-600" aria-label="Decrease"><Minus size={14} /></button>
                      <span className="w-8 text-center text-sm font-semibold">{ci.qty}</span>
                      <button onClick={() => setQty(ci.productId, ci.qty + 1)} className="p-2 text-slate-500 hover:text-brand-600" aria-label="Increase"><Plus size={14} /></button>
                    </span>
                    <Price price={p.price * ci.qty} mrp={p.mrp * ci.qty} />
                  </div>
                  <button onClick={() => { removeFromCart(ci.productId); notify('Removed from cart', 'info'); }} className="flex items-center gap-1 text-xs font-medium text-rose-600 hover:text-rose-700">
                    <Trash2 size={14} /> Remove
                  </button>
                </div>
              </div>
            </div>
          ))}
        </div>

        {/* summary */}
        <div className="space-y-3 self-start lg:sticky lg:top-32">
          <div className="card p-5">
            <h2 className="flex items-center gap-2 text-sm font-bold text-slate-900"><Tag size={15} className="text-accent-500" /> Coupons</h2>
            <div className="mt-3 flex gap-2">
              <input value={coupon} onChange={(e) => setCoupon(e.target.value)} placeholder="Enter code" className="input-field flex-1 uppercase" />
              <button onClick={applyCoupon} className="btn-outline !px-4 !py-2">Apply</button>
            </div>
            {applied && <p className="mt-2 text-xs font-semibold text-teal-700">{applied} applied — {COUPONS[applied].label}</p>}
            <p className="mt-1.5 text-[11px] text-slate-400">Try NEXUS10 or BIGSAVE</p>
          </div>

          <div className="card p-5">
            <h2 className="text-sm font-bold text-slate-900">Price details</h2>
            <dl className="mt-3 space-y-2 text-sm">
              <Row label={`Price (${cartCount} items)`} value={`₹${mrpTotal.toLocaleString('en-IN')}`} />
              <Row label="Discount" value={`− ₹${(mrpTotal - itemsTotal).toLocaleString('en-IN')}`} accent />
              {couponOff > 0 && <Row label={`Coupon ${applied}`} value={`− ₹${couponOff.toLocaleString('en-IN')}`} accent />}
              <Row label="Delivery" value={deliveryFee === 0 ? 'FREE' : `₹${deliveryFee}`} accent={deliveryFee === 0} />
              <div className="border-t border-dashed border-slate-200 pt-2">
                <Row label="Total payable" value={`₹${total.toLocaleString('en-IN')}`} bold />
              </div>
            </dl>
            <p className="mt-3 rounded-lg bg-teal-50 p-2.5 text-xs font-medium text-teal-800">
              You save ₹{(mrpTotal - itemsTotal + couponOff).toLocaleString('en-IN')} on this order
            </p>
            <button onClick={() => navigate('/checkout')} className="btn-accent mt-4 w-full !py-3">
              Proceed to checkout <ChevronRight size={16} />
            </button>
            <p className="mt-2 flex items-center justify-center gap-1 text-[11px] text-slate-400"><ShieldCheck size={12} /> Safe & secure payments</p>
          </div>
        </div>
      </div>
    </div>
  );
}

function Row({ label, value, bold, accent }: { label: string; value: string; bold?: boolean; accent?: boolean }) {
  return (
    <div className="flex items-center justify-between">
      <dt className={`${bold ? 'font-bold text-slate-900' : 'text-slate-500'}`}>{label}</dt>
      <dd className={`${bold ? 'text-base font-bold text-slate-900' : accent ? 'font-semibold text-teal-600' : 'text-slate-700'}`}>{value}</dd>
    </div>
  );
}

