import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { CheckCircle2, MapPin, CreditCard, ArrowLeft, FileDown, XCircle, Clock } from 'lucide-react';
import { invoicesApi, ordersApi, STATUS_LABEL } from '@/services/api';
import { useApp } from '@/state/AppContext';
import type { InvoiceSummary, Order } from '@/types';
import { StatusPill } from '@/pages/OrdersPage';

const fmtDate = (iso: string) =>
  new Date(iso).toLocaleString('en-IN', { day: 'numeric', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' });

export default function OrderDetailPage() {
  const { id } = useParams<{ id: string }>();
  const { user, notify } = useApp();
  const [order, setOrder] = useState<Order | null | undefined>(undefined);
  const [invoice, setInvoice] = useState<InvoiceSummary | null>(null);
  const [cancelling, setCancelling] = useState(false);

  const load = useCallback(async () => {
    if (!id) return;
    try {
      const o = await ordersApi.get(id);
      setOrder(o);
      setInvoice(await invoicesApi.forOrder(id));
      return o;
    } catch {
      setOrder(null);
    }
  }, [id]);

  useEffect(() => {
    if (!user) return;
    load();
    // payment confirmation + invoice generation are asynchronous: refresh briefly while they settle
    const t = setInterval(async () => {
      const o = await load();
      if (o && o.status !== 'pending_payment') clearInterval(t);
    }, 3000);
    const stop = setTimeout(() => clearInterval(t), 20000);
    return () => { clearInterval(t); clearTimeout(stop); };
  }, [user, load]);

  if (!user) return <div className="mx-auto max-w-md px-5 py-20 text-center"><Link to="/login" className="btn-primary">Sign in</Link></div>;
  if (order === undefined) return <div className="mx-auto max-w-2xl px-5 py-10"><div className="h-64 animate-pulse rounded-2xl bg-slate-100" /></div>;
  if (!order) {
    return (
      <div className="mx-auto max-w-md px-5 py-20 text-center">
        <p className="text-lg font-bold text-slate-800">Order not found</p>
        <Link to="/orders" className="btn-primary mt-4">Back to orders</Link>
      </div>
    );
  }

  const cancel = async () => {
    if (!window.confirm(`Cancel order ${order.id}? Stock is released and any online payment is refunded.`)) return;
    const reason = window.prompt('Reason for cancelling (optional)') ?? '';
    setCancelling(true);
    try {
      setOrder(await ordersApi.cancel(order.id, reason.trim() || undefined));
      notify(order.gateway === 'paynexus' ? 'Order cancelled — your refund has been initiated' : 'Order cancelled');
      setTimeout(load, 2500);
    } catch (e) {
      notify(e instanceof Error ? e.message : 'Could not cancel the order', 'error');
    } finally {
      setCancelling(false);
    }
  };

  const failed = order.status === 'cancelled' || order.status === 'payment_failed';

  return (
    <div className="mx-auto max-w-2xl px-4 py-5 sm:px-5 animate-fadeIn">
      <Link to="/orders" className="inline-flex items-center gap-1.5 text-sm text-slate-500 hover:text-brand-600">
        <ArrowLeft size={15} /> All orders
      </Link>
      <div className="card mt-4 p-6">
        <div className="flex flex-wrap items-center gap-3">
          <span className={`flex h-11 w-11 items-center justify-center rounded-full ${failed ? 'bg-rose-50' : 'bg-teal-50'}`}>
            {failed ? <XCircle size={22} className="text-rose-600" /> : <CheckCircle2 size={22} className="text-teal-600" />}
          </span>
          <div>
            <h1 className="text-lg font-bold text-slate-900">Order {order.id}</h1>
            <p className="text-xs text-slate-500">{fmtDate(order.placedAt)}</p>
          </div>
          <span className="ml-auto"><StatusPill status={order.status} /></span>
        </div>

        <div className="mt-6 space-y-3">
          {order.items.map((it) => (
            <Link to={`/product/${it.productId}`} key={it.productId} className="flex items-center gap-3 rounded-xl border border-slate-100 p-3 hover:border-brand-200">
              {it.image && <img src={it.image} alt={it.title} className="h-14 w-14 rounded-lg object-cover" />}
              <div className="min-w-0 flex-1">
                <p className="truncate text-sm font-medium text-slate-800">{it.title}</p>
                <p className="text-xs text-slate-500">Qty {it.qty} × ₹{it.price.toLocaleString('en-IN')}</p>
              </div>
              <span className="text-sm font-bold">₹{(it.price * it.qty).toLocaleString('en-IN')}</span>
            </Link>
          ))}
        </div>

        <div className="mt-6 grid gap-4 sm:grid-cols-2">
          <div className="rounded-xl bg-slate-50 p-4">
            <h3 className="flex items-center gap-1.5 text-xs font-bold uppercase tracking-wide text-slate-500"><MapPin size={12} /> Delivery to</h3>
            <p className="mt-2 text-sm font-semibold text-slate-800">{order.address.fullName}</p>
            <p className="text-xs leading-relaxed text-slate-500">
              {order.address.line1}{order.address.line2 ? `, ${order.address.line2}` : ''}, {order.address.city}, {order.address.state} – {order.address.pincode}
              <br />Phone: {order.address.phone}
            </p>
          </div>
          <div className="rounded-xl bg-slate-50 p-4">
            <h3 className="flex items-center gap-1.5 text-xs font-bold uppercase tracking-wide text-slate-500"><CreditCard size={12} /> Payment</h3>
            <p className="mt-2 text-sm font-semibold text-slate-800">{order.gateway === 'cod' ? 'Cash on delivery' : 'PayNexus'}</p>
            <p className="truncate font-mono text-[11px] text-slate-500">{order.paymentId}</p>
            <dl className="mt-2 space-y-1 text-xs text-slate-500">
              <div className="flex justify-between"><dt>Items</dt><dd>₹{order.itemsTotal.toLocaleString('en-IN')}</dd></div>
              <div className="flex justify-between"><dt>Delivery</dt><dd>{order.deliveryFee === 0 ? 'FREE' : `₹${order.deliveryFee}`}</dd></div>
              <div className="flex justify-between text-sm font-bold text-slate-800"><dt>Total</dt><dd>₹{order.total.toLocaleString('en-IN')}</dd></div>
            </dl>
          </div>
        </div>

        {/* timeline */}
        <div className="mt-6">
          <h3 className="text-xs font-bold uppercase tracking-wide text-slate-500">Tracking</h3>
          <ol className="mt-3 space-y-3 border-l-2 border-slate-100 pl-4">
            {order.history.map((h, i) => (
              <li key={i} className="relative">
                <span className="absolute -left-[23px] top-0.5 flex h-3.5 w-3.5 items-center justify-center rounded-full bg-white ring-2 ring-brand-500" />
                <p className="text-sm font-semibold text-slate-800">{STATUS_LABEL[h.status]}</p>
                <p className="text-xs text-slate-500">{fmtDate(h.at)}{h.note ? ` · ${h.note}` : ''}</p>
              </li>
            ))}
          </ol>
        </div>

        <div className="mt-6 flex flex-wrap gap-3 border-t border-slate-100 pt-5">
          {invoice ? (
            <button onClick={() => invoicesApi.download(order.id, invoice.invoiceNumber).catch((e) => notify(e.message, 'error'))} className="btn-outline !py-2">
              <FileDown size={16} /> {invoice.status === 'VOID' ? 'Invoice (void)' : 'Download invoice'} · {invoice.invoiceNumber}
            </button>
          ) : (
            order.status !== 'pending_payment' && !failed && (
              <span className="flex items-center gap-1.5 text-xs text-slate-500"><Clock size={13} /> Generating invoice…</span>
            )
          )}
          {order.cancellable && (
            <button onClick={cancel} disabled={cancelling} className="btn-outline ml-auto !py-2 !text-rose-600">
              <XCircle size={16} /> {cancelling ? 'Cancelling…' : 'Cancel order'}
            </button>
          )}
        </div>
      </div>
    </div>
  );
}
