import { useEffect, useMemo, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { CheckCircle2, CreditCard, Lock, MapPin, ShoppingBag, BadgeCheck, XCircle, ShieldCheck } from 'lucide-react';
import { ordersApi, paymentsApi, productsApi } from '@/services/api';
import type { CheckoutResponse } from '@/services/api';
import { useApp } from '@/state/AppContext';
import { appConfig } from '@/config/appConfig';
import type { Address, Product } from '@/types';

type Method = 'PAYNEXUS' | 'COD';

const GATEWAYS: { id: Method; label: string; hint: string; tint: string }[] = [
  { id: 'PAYNEXUS', label: 'PayNexus', hint: 'UPI, cards, netbanking, wallets', tint: 'bg-sky-50 border-sky-200 text-sky-700' },
  { id: 'COD', label: 'Cash on delivery', hint: 'Pay when it arrives', tint: 'bg-teal-50 border-teal-200 text-teal-700' },
];

export default function CheckoutPage() {
  const { cart, cartCount, user, reloadCart, notify } = useApp();
  const navigate = useNavigate();
  const [products, setProducts] = useState<Map<string, Product>>(new Map());
  const [gateway, setGateway] = useState<Method>(appConfig.payments.defaultMethod);
  const [sheet, setSheet] = useState<CheckoutResponse | null>(null);
  const [placing, setPlacing] = useState(false);
  const [done, setDone] = useState<{ id: string; gateway: string; paymentId: string | null } | null>(null);
  const [address, setAddress] = useState<Address>(() => ({
    fullName: user?.name ?? '',
    phone: '',
    line1: '',
    line2: '',
    city: '',
    state: '',
    pincode: '',
  }));

  useEffect(() => {
    if (user && !address.fullName) setAddress((a) => ({ ...a, fullName: user.name }));
  }, [user]); // eslint-disable-line react-hooks/exhaustive-deps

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

  const lines = useMemo(
    () => cart.map((ci) => ({ ci, p: products.get(ci.productId) })).filter((x) => x.p !== undefined),
    [cart, products],
  );
  const itemsTotal = lines.reduce((s, l) => s + l.p!.price * l.ci.qty, 0);
  const deliveryFee = itemsTotal === 0 || itemsTotal >= appConfig.commerce.freeDeliveryThreshold ? 0 : appConfig.commerce.deliveryFee;
  const total = itemsTotal + deliveryFee;

  const addressValid = address.fullName.trim() && /^\d{10}$/.test(address.phone.replace(/\D/g, '').slice(-10)) &&
    address.line1.trim() && address.city.trim() && address.state.trim() && /^\d{6}$/.test(address.pincode);

  const finish = (r: CheckoutResponse) => {
    setDone({ id: r.order.id, gateway: r.order.gateway, paymentId: r.payment.paymentId });
    reloadCart();
    notify('Order placed successfully!');
  };

  /** Step 1: the server prices the cart, reserves stock and opens a payment. */
  const pay = async () => {
    if (!user || !addressValid) return;
    setPlacing(true);
    try {
      const res = await ordersApi.checkout({ ...address, phone: address.phone.replace(/\D/g, '').slice(-10) }, gateway);
      if (res.payment.method === 'COD') finish(res);
      else if (res.payment.checkoutUrl && !res.payment.simulated) window.location.assign(res.payment.checkoutUrl);
      else setSheet(res);
    } catch (e) {
      notify(e instanceof Error ? e.message : 'Could not place the order', 'error');
    } finally {
      setPlacing(false);
    }
  };

  /** Step 2 (PayNexus): shopper approves/declines; the server re-checks the outcome with the gateway. */
  const completePayment = async (approve: boolean) => {
    if (!sheet) return;
    setPlacing(true);
    try {
      const status = await paymentsApi.confirm(sheet.payment.paymentId, approve);
      if (status.status === 'SUCCEEDED') {
        setSheet(null);
        finish(sheet);
      } else {
        setSheet(null);
        notify(status.failureReason ?? 'Payment failed — your items are still in the cart', 'error');
        reloadCart();
      }
    } catch (e) {
      notify(e instanceof Error ? e.message : 'Payment failed', 'error');
    } finally {
      setPlacing(false);
    }
  };

  /* success screen */
  if (done) {
    return (
      <div className="mx-auto max-w-lg px-5 py-14 text-center animate-fadeIn">
        <span className="mx-auto flex h-20 w-20 items-center justify-center rounded-full bg-teal-50">
          <CheckCircle2 size={44} className="text-teal-600" />
        </span>
        <h1 className="mt-5 text-2xl font-extrabold text-slate-900">Order confirmed!</h1>
        <p className="mt-2 text-sm text-slate-500">
          {done.gateway === 'cod' ? 'Pay on delivery' : 'Paid via PayNexus'} · Payment ID <span className="font-mono text-xs">{done.paymentId}</span>
        </p>
        <div className="card mt-6 p-5 text-left">
          <p className="text-sm font-bold text-slate-800">Order {done.id}</p>
          <p className="mt-1 text-sm text-slate-500">Arriving in 3–5 days. Track it anytime from My Orders.</p>
          <div className="mt-4 flex items-center gap-2 rounded-lg bg-brand-50 p-3 text-xs text-brand-700">
            <BadgeCheck size={15} /> A confirmation and your PDF invoice are on their way to {user?.email ?? 'your e-mail'}
          </div>
        </div>
        <div className="mt-6 flex justify-center gap-3">
          <Link to="/orders" className="btn-primary">View orders</Link>
          <Link to="/" className="btn-outline">Keep shopping</Link>
        </div>
      </div>
    );
  }

  if (!user) {
    return (
      <div className="mx-auto max-w-md px-5 py-20 text-center">
        <h1 className="text-xl font-bold text-slate-900">Sign in to checkout</h1>
        <button onClick={() => navigate('/login')} className="btn-primary mt-5">Sign in</button>
      </div>
    );
  }

  if (cartCount === 0) {
    return (
      <div className="mx-auto max-w-md px-5 py-20 text-center">
        <span className="mx-auto flex h-16 w-16 items-center justify-center rounded-full bg-slate-100"><ShoppingBag size={26} className="text-slate-400" /></span>
        <h1 className="mt-4 text-xl font-bold text-slate-900">Nothing to checkout</h1>
        <p className="mt-2 text-sm text-slate-500">Add some products to your cart first.</p>
        <Link to="/search" className="btn-primary mt-5">Browse products</Link>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-5xl px-4 py-5 sm:px-5">
      <h1 className="text-xl font-bold text-slate-900">Checkout</h1>
      <div className="mt-5 grid gap-6 lg:grid-cols-[1fr_340px]">
        <div className="space-y-4">
          {/* address */}
          <div className="card p-5">
            <h2 className="flex items-center gap-2 text-sm font-bold text-slate-900"><MapPin size={15} className="text-accent-500" /> Delivery address</h2>
            <div className="mt-4 grid gap-3 sm:grid-cols-2">
              <Field label="Full name" value={address.fullName} onChange={(v) => setAddress({ ...address, fullName: v })} />
              <Field label="Phone (10 digit)" value={address.phone} onChange={(v) => setAddress({ ...address, phone: v.replace(/\D/g, '').slice(0, 10) })} />
              <div className="sm:col-span-2">
                <Field label="Address (house no, street, area)" value={address.line1} onChange={(v) => setAddress({ ...address, line1: v })} />
              </div>
              <div className="sm:col-span-2">
                <Field label="Landmark (optional)" value={address.line2 ?? ''} onChange={(v) => setAddress({ ...address, line2: v })} />
              </div>
              <Field label="City" value={address.city} onChange={(v) => setAddress({ ...address, city: v })} />
              <div className="grid grid-cols-2 gap-3">
                <Field label="State" value={address.state} onChange={(v) => setAddress({ ...address, state: v })} />
                <Field label="Pincode" value={address.pincode} onChange={(v) => setAddress({ ...address, pincode: v.replace(/\D/g, '').slice(0, 6) })} />
              </div>
            </div>
          </div>

          {/* gateway */}
          <div className="card p-5">
            <h2 className="flex items-center gap-2 text-sm font-bold text-slate-900">
              <CreditCard size={15} className="text-accent-500" /> Payment method
              <span className="ml-auto rounded-full bg-teal-50 px-2 py-0.5 text-[10px] font-bold uppercase tracking-wide text-teal-700">Secured by PayNexus</span>
            </h2>
            <div className="mt-4 grid gap-2.5 sm:grid-cols-2">
              {GATEWAYS.map((g) => (
                <button
                  key={g.id}
                  onClick={() => setGateway(g.id)}
                  className={`rounded-xl border-2 p-3.5 text-left transition-all active:scale-[0.98] ${
                    gateway === g.id ? `${g.tint} border-current shadow-sm` : 'border-slate-200 hover:border-slate-300'
                  }`}
                >
                  <span className="block text-sm font-bold">{g.label}</span>
                  <span className="mt-0.5 block text-[11px] leading-snug text-slate-500">{g.hint}</span>
                </button>
              ))}
            </div>
            <p className="mt-3 flex items-center gap-1.5 text-[11px] text-slate-400">
              <Lock size={11} /> Prices and totals are calculated by our servers. Card details are handled only by PayNexus.
            </p>
          </div>
        </div>

        {/* summary */}
        <div className="card self-start p-5 lg:sticky lg:top-32">
          <h2 className="text-sm font-bold text-slate-900">Order summary ({cartCount} items)</h2>
          <div className="mt-3 max-h-64 space-y-3 overflow-y-auto pr-1">
            {lines.map(({ ci, p }) => (
              <div key={ci.productId} className="flex items-center gap-3">
                <img src={p!.images[0]} alt="" className="h-12 w-12 rounded-lg object-cover" />
                <div className="min-w-0 flex-1">
                  <p className="truncate text-xs font-medium text-slate-700">{p!.title}</p>
                  <p className="text-[11px] text-slate-400">Qty {ci.qty}</p>
                </div>
                <span className="text-xs font-bold text-slate-800">₹{(p!.price * ci.qty).toLocaleString('en-IN')}</span>
              </div>
            ))}
          </div>
          <dl className="mt-4 space-y-1.5 border-t border-dashed border-slate-200 pt-3 text-sm">
            <div className="flex justify-between"><dt className="text-slate-500">Items total</dt><dd>₹{itemsTotal.toLocaleString('en-IN')}</dd></div>
            <div className="flex justify-between"><dt className="text-slate-500">Delivery</dt><dd className={deliveryFee === 0 ? 'font-semibold text-teal-600' : ''}>{deliveryFee === 0 ? 'FREE' : `₹${deliveryFee}`}</dd></div>
            <div className="flex justify-between pt-1 text-base font-bold text-slate-900"><dt>Total</dt><dd>₹{total.toLocaleString('en-IN')}</dd></div>
          </dl>
          <button onClick={pay} disabled={placing || !addressValid} className="btn-accent mt-4 w-full !py-3">
            {placing ? (
              <span className="flex items-center gap-2">
                <span className="h-4 w-4 animate-spin rounded-full border-2 border-white/40 border-t-white" />
                Placing order…
              </span>
            ) : (
              <>{gateway === 'COD' ? `Place order · ₹${total.toLocaleString('en-IN')}` : `Pay ₹${total.toLocaleString('en-IN')} securely`}</>
            )}
          </button>
          {!addressValid && <p className="mt-2 text-center text-[11px] text-rose-500">Complete the delivery address to continue</p>}
        </div>
      </div>

      {sheet && (
        <div className="fixed inset-0 z-50 flex items-end justify-center bg-slate-900/50 p-4 sm:items-center animate-fadeIn">
          <div className="w-full max-w-sm overflow-hidden rounded-2xl bg-white shadow-lift">
            <div className="flex items-center gap-2 bg-gradient-to-r from-sky-600 to-brand-600 px-5 py-4 text-white">
              <ShieldCheck size={18} />
              <span className="font-bold">PayNexus</span>
              {sheet.payment.simulated && <span className="ml-auto rounded bg-white/20 px-2 py-0.5 text-[10px] font-bold uppercase">Sandbox</span>}
            </div>
            <div className="p-5">
              <p className="text-xs text-slate-500">Paying ShopNexus for order</p>
              <p className="font-mono text-sm font-bold text-slate-800">{sheet.order.id}</p>
              <p className="mt-3 text-3xl font-extrabold text-slate-900">₹{sheet.order.total.toLocaleString('en-IN')}</p>
              <p className="mt-1 font-mono text-[11px] text-slate-400">{sheet.payment.gatewayReference}</p>
              <div className="mt-5 grid gap-2">
                <button onClick={() => completePayment(true)} disabled={placing} className="btn-accent w-full !py-3">
                  {placing ? 'Verifying with PayNexus…' : <><CheckCircle2 size={16} /> Approve payment</>}
                </button>
                <button onClick={() => completePayment(false)} disabled={placing} className="btn-outline w-full !py-2.5 !text-rose-600">
                  <XCircle size={16} /> Decline (simulate failure)
                </button>
              </div>
              <p className="mt-3 text-center text-[11px] text-slate-400">Your stock is reserved for 30 minutes.</p>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

function Field({ label, value, onChange }: { label: string; value: string; onChange: (v: string) => void }) {
  return (
    <label className="block">
      <span className="mb-1 block text-xs font-medium text-slate-500">{label}</span>
      <input value={value} onChange={(e) => onChange(e.target.value)} className="input-field" />
    </label>
  );
}
