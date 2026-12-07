import { Link, useParams } from 'react-router-dom';
import { CheckCircle2, MapPin, CreditCard, ArrowLeft } from 'lucide-react';
import { orderService } from '@/services/store';
import { useApp } from '@/state/AppContext';

export default function OrderDetailPage() {
  const { id } = useParams<{ id: string }>();
  const { user } = useApp();

  if (!user) return <div className="mx-auto max-w-md px-5 py-20 text-center"><Link to="/login" className="btn-primary">Sign in</Link></div>;

  const order = orderService.list(user.id).find((o) => o.id === id);
  if (!order) {
    return (
      <div className="mx-auto max-w-md px-5 py-20 text-center">
        <p className="text-lg font-bold text-slate-800">Order not found</p>
        <Link to="/orders" className="btn-primary mt-4">Back to orders</Link>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-2xl px-4 py-5 sm:px-5 animate-fadeIn">
      <Link to="/orders" className="inline-flex items-center gap-1.5 text-sm text-slate-500 hover:text-brand-600">
        <ArrowLeft size={15} /> All orders
      </Link>
      <div className="card mt-4 p-6">
        <div className="flex items-center gap-3">
          <span className="flex h-11 w-11 items-center justify-center rounded-full bg-teal-50"><CheckCircle2 size={22} className="text-teal-600" /></span>
          <div>
            <h1 className="text-lg font-bold text-slate-900">Order {order.id}</h1>
            <p className="text-xs text-slate-500">
              {new Date(order.placedAt).toLocaleString('en-IN', { day: 'numeric', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' })}
            </p>
          </div>
          <span className="ml-auto rounded-full bg-teal-600 px-3 py-1 text-xs font-bold capitalize text-white">{order.status}</span>
        </div>

        <div className="mt-6 space-y-3">
          {order.items.map((it) => (
            <div key={it.productId} className="flex items-center gap-3 rounded-xl border border-slate-100 p-3">
              <img src={it.image} alt={it.title} className="h-14 w-14 rounded-lg object-cover" />
              <div className="min-w-0 flex-1">
                <p className="truncate text-sm font-medium text-slate-800">{it.title}</p>
                <p className="text-xs text-slate-500">Qty {it.qty} × ₹{it.price.toLocaleString('en-IN')}</p>
              </div>
              <span className="text-sm font-bold">₹{(it.price * it.qty).toLocaleString('en-IN')}</span>
            </div>
          ))}
        </div>

        <div className="mt-6 grid gap-4 sm:grid-cols-2">
          <div className="rounded-xl bg-slate-50 p-4">
            <h3 className="flex items-center gap-1.5 text-xs font-bold uppercase tracking-wide text-slate-500"><MapPin size={12} /> Delivery to</h3>
            <p className="mt-2 text-sm font-semibold text-slate-800">{order.address.fullName}</p>
            <p className="text-xs leading-relaxed text-slate-500">
              {order.address.line1}, {order.address.city}, {order.address.state} – {order.address.pincode}<br />Phone: {order.address.phone}
            </p>
          </div>
          <div className="rounded-xl bg-slate-50 p-4">
            <h3 className="flex items-center gap-1.5 text-xs font-bold uppercase tracking-wide text-slate-500"><CreditCard size={12} /> Payment</h3>
            <p className="mt-2 text-sm font-semibold capitalize text-slate-800">{order.gateway === 'cod' ? 'Cash on delivery' : order.gateway}</p>
            <p className="font-mono text-[11px] text-slate-500">{order.paymentId}</p>
            <dl className="mt-2 space-y-1 text-xs text-slate-500">
              <div className="flex justify-between"><dt>Items</dt><dd>₹{order.itemsTotal.toLocaleString('en-IN')}</dd></div>
              <div className="flex justify-between"><dt>Delivery</dt><dd>{order.deliveryFee === 0 ? 'FREE' : `₹${order.deliveryFee}`}</dd></div>
              <div className="flex justify-between text-sm font-bold text-slate-800"><dt>Total</dt><dd>₹{order.total.toLocaleString('en-IN')}</dd></div>
            </dl>
          </div>
        </div>
      </div>
    </div>
  );
}
