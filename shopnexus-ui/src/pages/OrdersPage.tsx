import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Package, Truck, CheckCircle2, ChevronRight, XCircle } from 'lucide-react';
import { ordersApi, STATUS_LABEL } from '@/services/api';
import { useApp } from '@/state/AppContext';
import type { Order, OrderStatus } from '@/types';

const STEPS: { id: OrderStatus; label: string }[] = [
  { id: 'confirmed', label: 'Confirmed' },
  { id: 'packed', label: 'Packed' },
  { id: 'shipped', label: 'Shipped' },
  { id: 'delivered', label: 'Delivered' },
];

export default function OrdersPage() {
  const { user, notify } = useApp();
  const navigate = useNavigate();
  const [orders, setOrders] = useState<Order[] | null>(null);

  useEffect(() => {
    if (user) ordersApi.list().then((p) => setOrders(p.items)).catch((e) => { notify(e.message, 'error'); setOrders([]); });
  }, [user, notify]);

  if (!user) {
    return (
      <div className="mx-auto max-w-md px-5 py-20 text-center">
        <h1 className="text-xl font-bold text-slate-900">Sign in to see your orders</h1>
        <button onClick={() => navigate('/login')} className="btn-primary mt-5">Sign in</button>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-4xl px-4 py-5 sm:px-5">
      <h1 className="text-xl font-bold text-slate-900">My Orders</h1>
      {orders === null ? (
        <div className="mt-6 space-y-3">{Array.from({ length: 2 }).map((_, i) => <div key={i} className="h-32 animate-pulse rounded-xl bg-slate-100" />)}</div>
      ) : orders.length === 0 ? (
        <div className="card mt-6 p-12 text-center">
          <span className="mx-auto flex h-16 w-16 items-center justify-center rounded-full bg-slate-100"><Package size={26} className="text-slate-400" /></span>
          <h2 className="mt-4 text-lg font-bold text-slate-900">No orders yet</h2>
          <p className="mt-1 text-sm text-slate-500">When you place an order it will show up here.</p>
          <Link to="/search" className="btn-primary mt-5">Start shopping</Link>
        </div>
      ) : (
        <div className="mt-5 space-y-4">
          {orders.map((o) => {
            const stepIdx = STEPS.findIndex((s) => s.id === o.status);
            return (
              <div key={o.id} className="card overflow-hidden">
                <div className="flex flex-wrap items-center gap-3 border-b border-slate-100 bg-slate-50/70 px-5 py-3">
                  <span className="text-sm font-bold text-slate-800">{o.id}</span>
                  <span className="rounded-full bg-teal-50 px-2 py-0.5 text-[11px] font-bold uppercase tracking-wide text-teal-700">
                    {o.gateway === 'cod' ? 'COD' : 'PayNexus'}
                  </span>
                  <StatusPill status={o.status} />
                  <span className="ml-auto text-xs text-slate-500">
                    Placed {new Date(o.placedAt).toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' })}
                  </span>
                </div>

                {/* tracker */}
                {stepIdx < 0 ? (
                  <div className="mx-5 mt-5 flex items-center gap-2 rounded-lg bg-rose-50 px-3 py-2 text-xs font-medium text-rose-700">
                    <XCircle size={14} /> {STATUS_LABEL[o.status]}
                  </div>
                ) : (
                <div className="px-5 pt-5">
                  <div className="flex items-center">
                    {STEPS.map((s, i) => (
                      <div key={s.id} className="flex flex-1 items-center last:flex-none">
                        <div className="flex flex-col items-center gap-1">
                          <span className={`flex h-7 w-7 items-center justify-center rounded-full text-[10px] font-bold ${i <= stepIdx ? 'bg-teal-600 text-white' : 'bg-slate-200 text-slate-500'}`}>
                            {i <= stepIdx ? <CheckCircle2 size={14} /> : i + 1}
                          </span>
                          <span className={`text-[10px] font-medium ${i <= stepIdx ? 'text-teal-700' : 'text-slate-400'}`}>{s.label}</span>
                        </div>
                        {i < STEPS.length - 1 && <div className={`mx-1 mb-4 h-0.5 flex-1 ${i < stepIdx ? 'bg-teal-500' : 'bg-slate-200'}`} />}
                      </div>
                    ))}
                  </div>
                </div>
                )}

                <div className="flex flex-wrap items-center gap-3 p-5">
                  <div className="flex -space-x-3">
                    {o.items.slice(0, 3).map((it) => (
                      <img key={it.productId} src={it.image ?? ''} alt={it.title} className="h-12 w-12 rounded-lg border-2 border-white object-cover shadow-sm" />
                    ))}
                  </div>
                  <div className="min-w-0 flex-1">
                    <p className="truncate text-sm font-medium text-slate-800">{o.items[0].title}{o.items.length > 1 && ` + ${o.items.length - 1} more`}</p>
                    <p className="text-xs text-slate-500 flex items-center gap-1">
                      <Truck size={11} /> {o.address.city}, {o.address.state} · <span className="font-bold text-slate-700">₹{o.total.toLocaleString('en-IN')}</span>
                    </p>
                  </div>
                  <Link to={`/orders/${o.id}`} className="btn-outline !px-4 !py-2">
                    Details <ChevronRight size={14} />
                  </Link>
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}

export function StatusPill({ status }: { status: Order['status'] }) {
  const tone =
    status === 'cancelled' || status === 'payment_failed' ? 'bg-rose-50 text-rose-700'
      : status === 'pending_payment' ? 'bg-amber-50 text-amber-700'
        : status === 'delivered' ? 'bg-teal-600 text-white'
          : 'bg-brand-50 text-brand-700';
  return <span className={`rounded-full px-2 py-0.5 text-[11px] font-bold ${tone}`}>{STATUS_LABEL[status]}</span>;
}
