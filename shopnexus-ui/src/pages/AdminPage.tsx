import { useCallback, useEffect, useState } from 'react';
import type { ReactNode } from 'react';
import { Link } from 'react-router-dom';
import {
  LayoutDashboard, Package, Boxes, Users, CreditCard, FileText, Bell, ShoppingBag, RefreshCw, IndianRupee,
  AlertTriangle, FileDown, Search,
} from 'lucide-react';
import { adminApi, NEXT_STATUSES, STATUS_LABEL } from '@/services/api';
import type { AdminNotification, AdminPayment, DashboardData, StockLevel } from '@/services/api';
import { useApp } from '@/state/AppContext';
import type { InvoiceSummary, Order, OrderStatus, Page, Product, User } from '@/types';
import { StatusPill } from '@/pages/OrdersPage';

type Tab = 'overview' | 'orders' | 'products' | 'inventory' | 'users' | 'payments' | 'invoices' | 'notifications';

const TABS: { id: Tab; label: string; icon: ReactNode }[] = [
  { id: 'overview', label: 'Overview', icon: <LayoutDashboard size={16} /> },
  { id: 'orders', label: 'Orders', icon: <ShoppingBag size={16} /> },
  { id: 'products', label: 'Products', icon: <Package size={16} /> },
  { id: 'inventory', label: 'Inventory', icon: <Boxes size={16} /> },
  { id: 'users', label: 'Users', icon: <Users size={16} /> },
  { id: 'payments', label: 'Payments', icon: <CreditCard size={16} /> },
  { id: 'invoices', label: 'Invoices', icon: <FileText size={16} /> },
  { id: 'notifications', label: 'Notifications', icon: <Bell size={16} /> },
];

const inr = (n: number) => `₹${Number(n).toLocaleString('en-IN', { maximumFractionDigits: 2 })}`;
const when = (iso?: string | null) => (iso ? new Date(iso).toLocaleString('en-IN', { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' }) : '—');

/** Generic loader with error toast. */
function useLoad<T>(fn: () => Promise<T>, deps: unknown[]) {
  const { notify } = useApp();
  const [data, setData] = useState<T | null>(null);
  const [loading, setLoading] = useState(true);
  const reload = useCallback(async () => {
    setLoading(true);
    try {
      setData(await fn());
    } catch (e) {
      notify(e instanceof Error ? e.message : 'Failed to load', 'error');
    } finally {
      setLoading(false);
    }
  }, deps); // eslint-disable-line react-hooks/exhaustive-deps
  useEffect(() => { reload(); }, [reload]);
  return { data, loading, reload };
}

export default function AdminPage() {
  const { user, isAdmin, authReady } = useApp();
  const [tab, setTab] = useState<Tab>('overview');

  if (!authReady) return <div className="mx-auto max-w-7xl px-5 py-10"><div className="h-64 animate-pulse rounded-2xl bg-slate-100" /></div>;
  if (!user || !isAdmin) {
    return (
      <div className="mx-auto max-w-md px-5 py-20 text-center">
        <h1 className="text-xl font-bold text-slate-900">Admins only</h1>
        <p className="mt-2 text-sm text-slate-500">Sign in with an administrator account to open the console.</p>
        <Link to="/login?returnTo=/admin" className="btn-primary mt-5">Sign in</Link>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-7xl px-4 py-5 sm:px-5">
      <div className="flex items-center gap-3">
        <h1 className="text-xl font-bold text-slate-900">Admin console</h1>
        <span className="rounded-full bg-brand-50 px-2.5 py-0.5 text-xs font-semibold text-brand-700">{user.email}</span>
      </div>
      <div className="mt-4 flex gap-1 overflow-x-auto border-b border-slate-200 no-scrollbar">
        {TABS.map((t) => (
          <button key={t.id} onClick={() => setTab(t.id)}
            className={`flex items-center gap-1.5 whitespace-nowrap border-b-2 px-3 py-2.5 text-sm font-medium transition-colors ${tab === t.id ? 'border-brand-500 text-brand-700' : 'border-transparent text-slate-500 hover:text-slate-800'}`}>
            {t.icon} {t.label}
          </button>
        ))}
      </div>
      <div className="mt-5">
        {tab === 'overview' && <Overview />}
        {tab === 'orders' && <OrdersTab />}
        {tab === 'products' && <ProductsTab />}
        {tab === 'inventory' && <InventoryTab />}
        {tab === 'users' && <UsersTab />}
        {tab === 'payments' && <PaymentsTab />}
        {tab === 'invoices' && <InvoicesTab />}
        {tab === 'notifications' && <NotificationsTab />}
      </div>
    </div>
  );
}

/* ---------------- overview ---------------- */

function Overview() {
  const { data, loading, reload } = useLoad<DashboardData>(() => adminApi.dashboard(), []);
  if (!data) return <Skeleton loading={loading} />;
  const maxRevenue = Math.max(1, ...data.orders.daily.map((d) => Number(d.revenue)));
  return (
    <div className="space-y-5">
      <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-5">
        <Stat icon={<IndianRupee size={16} />} label="Revenue" value={inr(data.orders.revenue)} />
        <Stat icon={<ShoppingBag size={16} />} label="Orders" value={data.orders.totalOrders} />
        <Stat icon={<Users size={16} />} label="Customers" value={data.users} />
        <Stat icon={<Package size={16} />} label="Active products" value={data.activeProducts} />
        <Stat icon={<Bell size={16} />} label="Failed e-mails" value={data.failedNotifications} warn={data.failedNotifications > 0} />
      </div>
      <div className="grid gap-5 lg:grid-cols-[1fr_340px]">
        <div className="card p-5">
          <div className="flex items-center">
            <h2 className="text-sm font-bold text-slate-900">Revenue · last 14 days</h2>
            <button onClick={reload} className="ml-auto text-slate-400 hover:text-brand-600" aria-label="Refresh"><RefreshCw size={15} /></button>
          </div>
          {data.orders.daily.length === 0 ? (
            <p className="mt-6 text-sm text-slate-500">No paid orders yet.</p>
          ) : (
            <div className="mt-5 flex h-44 items-end gap-2">
              {data.orders.daily.map((d) => (
                <div key={d.day} className="group flex flex-1 flex-col items-center gap-1" title={`${d.day}: ${inr(d.revenue)} · ${d.orders} orders`}>
                  <span className="text-[10px] font-semibold text-slate-500 opacity-0 group-hover:opacity-100">{inr(d.revenue)}</span>
                  <div className="w-full rounded-t-md bg-brand-500/80 group-hover:bg-brand-600" style={{ height: `${(Number(d.revenue) / maxRevenue) * 130 + 4}px` }} />
                  <span className="text-[10px] text-slate-400">{d.day.slice(5)}</span>
                </div>
              ))}
            </div>
          )}
          <div className="mt-5 flex flex-wrap gap-2">
            {Object.entries(data.orders.byStatus).map(([s, n]) => (
              <span key={s} className="rounded-lg bg-slate-50 px-2.5 py-1 text-xs text-slate-600">
                {STATUS_LABEL[s.toLowerCase() as OrderStatus] ?? s}: <b>{n}</b>
              </span>
            ))}
          </div>
        </div>
        <div className="card p-5">
          <h2 className="flex items-center gap-1.5 text-sm font-bold text-slate-900"><AlertTriangle size={15} className="text-amber-500" /> Low stock</h2>
          {data.lowStock.length === 0 ? <p className="mt-3 text-sm text-slate-500">All products are well stocked.</p> : (
            <ul className="mt-3 divide-y divide-slate-100 text-sm">
              {data.lowStock.map((s) => (
                <li key={s.productId} className="flex items-center justify-between py-2">
                  <Link to={`/product/${s.productId}`} className="text-slate-700 hover:text-brand-600">Product #{s.productId}</Link>
                  <span className={`font-bold ${s.available === 0 ? 'text-rose-600' : 'text-amber-600'}`}>{s.available} left</span>
                </li>
              ))}
            </ul>
          )}
        </div>
      </div>
    </div>
  );
}

/* ---------------- orders ---------------- */

function OrdersTab() {
  const { notify } = useApp();
  const [status, setStatus] = useState('');
  const [q, setQ] = useState('');
  const [query, setQuery] = useState('');
  const [page, setPage] = useState(0);
  const { data, loading, reload } = useLoad<Page<Order>>(() => adminApi.orders(status || undefined, query || undefined, page), [status, query, page]);

  const change = async (o: Order, next: string) => {
    if (!next) return;
    const note = next === 'cancelled' ? window.prompt('Cancellation note for the customer') ?? undefined : undefined;
    try {
      await adminApi.setOrderStatus(o.id, next, note);
      notify(`${o.id} → ${STATUS_LABEL[next as OrderStatus]}`);
      reload();
    } catch (e) {
      notify(e instanceof Error ? e.message : 'Update failed', 'error');
    }
  };

  return (
    <div className="card overflow-hidden">
      <Toolbar>
        <select value={status} onChange={(e) => { setStatus(e.target.value); setPage(0); }} className="input-field !w-auto !py-1.5 text-sm">
          <option value="">All statuses</option>
          {Object.keys(STATUS_LABEL).map((s) => <option key={s} value={s}>{STATUS_LABEL[s as OrderStatus]}</option>)}
        </select>
        <SearchBox value={q} onChange={setQ} onSubmit={() => { setQuery(q); setPage(0); }} placeholder="Order no. or e-mail" />
      </Toolbar>
      <Table loading={loading} head={['Order', 'Customer', 'Items', 'Total', 'Payment', 'Status', 'Placed', 'Action']}>
        {data?.items.map((o) => (
          <tr key={o.id} className="border-t border-slate-100">
            <td className="px-4 py-2.5 font-mono text-xs font-semibold">{o.id}</td>
            <td className="px-4 py-2.5 text-xs">{o.address.fullName}<br /><span className="text-slate-400">{o.customerEmail}</span></td>
            <td className="px-4 py-2.5 text-xs">{o.items.reduce((s, i) => s + i.qty, 0)}</td>
            <td className="px-4 py-2.5 text-sm font-semibold">{inr(o.total)}</td>
            <td className="px-4 py-2.5 text-xs uppercase">{o.gateway}</td>
            <td className="px-4 py-2.5"><StatusPill status={o.status} /></td>
            <td className="px-4 py-2.5 text-xs text-slate-500">{when(o.placedAt)}</td>
            <td className="px-4 py-2.5">
              {NEXT_STATUSES[o.status].filter((s) => s !== 'payment_failed' && s !== 'confirmed').length > 0 ? (
                <select value="" onChange={(e) => change(o, e.target.value)} className="input-field !w-auto !py-1 text-xs">
                  <option value="">Move to…</option>
                  {NEXT_STATUSES[o.status].filter((s) => s !== 'payment_failed' && s !== 'confirmed').map((s) => (
                    <option key={s} value={s}>{STATUS_LABEL[s]}</option>
                  ))}
                </select>
              ) : <span className="text-xs text-slate-400">—</span>}
            </td>
          </tr>
        ))}
      </Table>
      <Pager page={page} data={data} onPage={setPage} />
    </div>
  );
}

/* ---------------- products ---------------- */

function ProductsTab() {
  const { notify } = useApp();
  const [q, setQ] = useState('');
  const [query, setQuery] = useState('');
  const [page, setPage] = useState(0);
  const { data, loading, reload } = useLoad<Page<Product>>(() => adminApi.products(query || undefined, page), [query, page]);

  const toggle = async (p: Product) => {
    try {
      await adminApi.setProductActive(p.id, !p.active);
      notify(`${p.title} ${p.active ? 'hidden from' : 'published to'} the store`);
      reload();
    } catch (e) {
      notify(e instanceof Error ? e.message : 'Update failed', 'error');
    }
  };

  return (
    <div className="card overflow-hidden">
      <Toolbar><SearchBox value={q} onChange={setQ} onSubmit={() => { setQuery(q); setPage(0); }} placeholder="Search products" /></Toolbar>
      <Table loading={loading} head={['Product', 'SKU', 'Category', 'Price', 'MRP', 'Rating', 'Stock', 'Visible']}>
        {data?.items.map((p) => (
          <tr key={p.id} className="border-t border-slate-100">
            <td className="px-4 py-2.5">
              <Link to={`/product/${p.id}`} className="flex items-center gap-2 text-sm hover:text-brand-600">
                <img src={p.images[0]} alt="" className="h-9 w-9 rounded object-cover" />
                <span className="line-clamp-1 max-w-[260px]">{p.title}</span>
              </Link>
            </td>
            <td className="px-4 py-2.5 font-mono text-xs">{p.sku}</td>
            <td className="px-4 py-2.5 text-xs">{p.categoryLabel}</td>
            <td className="px-4 py-2.5 text-sm font-semibold">{inr(p.price)}</td>
            <td className="px-4 py-2.5 text-xs text-slate-500">{inr(p.mrp)}</td>
            <td className="px-4 py-2.5 text-xs">{p.rating} ({p.ratingCount})</td>
            <td className={`px-4 py-2.5 text-sm font-bold ${p.stock === 0 ? 'text-rose-600' : p.stock < 12 ? 'text-amber-600' : ''}`}>{p.stock}</td>
            <td className="px-4 py-2.5">
              <button onClick={() => toggle(p)} className={`rounded-full px-2.5 py-0.5 text-xs font-bold ${p.active ? 'bg-teal-50 text-teal-700' : 'bg-slate-100 text-slate-500'}`}>
                {p.active ? 'Live' : 'Hidden'}
              </button>
            </td>
          </tr>
        ))}
      </Table>
      <Pager page={page} data={data} onPage={setPage} />
    </div>
  );
}

/* ---------------- inventory ---------------- */

function InventoryTab() {
  const { notify } = useApp();
  const { data, loading, reload } = useLoad<StockLevel[]>(() => adminApi.inventory(), []);
  const [edits, setEdits] = useState<Record<number, string>>({});

  const save = async (s: StockLevel) => {
    const value = Number(edits[s.productId]);
    if (!Number.isInteger(value) || value < 0) return notify('Enter a whole number ≥ 0', 'error');
    try {
      await adminApi.setStock(s.productId, value);
      notify(`Stock for product #${s.productId} set to ${value}`);
      setEdits((e) => { const n = { ...e }; delete n[s.productId]; return n; });
      reload();
    } catch (e) {
      notify(e instanceof Error ? e.message : 'Update failed', 'error');
    }
  };

  return (
    <div className="card overflow-hidden">
      <Table loading={loading} head={['Product', 'On hand', 'Reserved', 'Available', 'Reorder at', 'Set on hand']}>
        {data?.map((s) => (
          <tr key={s.productId} className="border-t border-slate-100">
            <td className="px-4 py-2.5 text-sm"><Link to={`/product/${s.productId}`} className="hover:text-brand-600">#{s.productId}</Link></td>
            <td className="px-4 py-2.5 text-sm">{s.onHand}</td>
            <td className="px-4 py-2.5 text-sm text-amber-600">{s.reserved}</td>
            <td className={`px-4 py-2.5 text-sm font-bold ${s.available <= s.reorderLevel ? 'text-rose-600' : 'text-teal-700'}`}>{s.available}</td>
            <td className="px-4 py-2.5 text-xs text-slate-500">{s.reorderLevel}</td>
            <td className="px-4 py-2.5">
              <div className="flex gap-1.5">
                <input type="number" min={0} value={edits[s.productId] ?? ''} placeholder={String(s.onHand)}
                  onChange={(e) => setEdits((x) => ({ ...x, [s.productId]: e.target.value }))} className="input-field !w-24 !py-1 text-sm" />
                <button disabled={edits[s.productId] === undefined} onClick={() => save(s)} className="btn-primary !px-3 !py-1 text-xs disabled:opacity-40">Save</button>
              </div>
            </td>
          </tr>
        ))}
      </Table>
    </div>
  );
}

/* ---------------- users ---------------- */

function UsersTab() {
  const { notify, user: me } = useApp();
  const [q, setQ] = useState('');
  const [query, setQuery] = useState('');
  const [page, setPage] = useState(0);
  const { data, loading, reload } = useLoad<Page<User>>(() => adminApi.users(query || undefined, page), [query, page]);

  const toggleRole = async (u: User) => {
    const role = u.role === 'ADMIN' ? 'CUSTOMER' : 'ADMIN';
    if (!window.confirm(`Make ${u.name} ${role === 'ADMIN' ? 'an admin' : 'a customer'}?`)) return;
    try {
      await adminApi.setRole(u.id, role);
      notify(`${u.name} is now ${role.toLowerCase()}`);
      reload();
    } catch (e) {
      notify(e instanceof Error ? e.message : 'Update failed', 'error');
    }
  };

  return (
    <div className="card overflow-hidden">
      <Toolbar><SearchBox value={q} onChange={setQ} onSubmit={() => { setQuery(q); setPage(0); }} placeholder="Name or e-mail" /></Toolbar>
      <Table loading={loading} head={['User', 'E-mail', 'Role', 'Status', 'Joined', 'Last login', '']}>
        {data?.items.map((u) => (
          <tr key={u.id} className="border-t border-slate-100">
            <td className="px-4 py-2.5 text-sm font-medium">{u.name}</td>
            <td className="px-4 py-2.5 text-xs">{u.email ?? '—'}</td>
            <td className="px-4 py-2.5"><span className={`rounded-full px-2 py-0.5 text-[11px] font-bold ${u.role === 'ADMIN' ? 'bg-brand-50 text-brand-700' : 'bg-slate-100 text-slate-600'}`}>{u.role}</span></td>
            <td className="px-4 py-2.5 text-xs">{u.status}</td>
            <td className="px-4 py-2.5 text-xs text-slate-500">{when(u.createdAt)}</td>
            <td className="px-4 py-2.5 text-xs text-slate-500">{when(u.lastLoginAt)}</td>
            <td className="px-4 py-2.5">
              {u.id !== me?.id && (
                <button onClick={() => toggleRole(u)} className="text-xs font-semibold text-brand-600 hover:underline">
                  {u.role === 'ADMIN' ? 'Revoke admin' : 'Make admin'}
                </button>
              )}
            </td>
          </tr>
        ))}
      </Table>
      <Pager page={page} data={data} onPage={setPage} />
    </div>
  );
}

/* ---------------- payments / invoices / notifications ---------------- */

function PaymentsTab() {
  const [status, setStatus] = useState('');
  const [page, setPage] = useState(0);
  const { data, loading } = useLoad<Page<AdminPayment>>(() => adminApi.payments(status || undefined, page), [status, page]);
  return (
    <div className="card overflow-hidden">
      <Toolbar>
        <select value={status} onChange={(e) => { setStatus(e.target.value); setPage(0); }} className="input-field !w-auto !py-1.5 text-sm">
          <option value="">All statuses</option>
          {['CREATED', 'PENDING_COLLECTION', 'SUCCEEDED', 'FAILED', 'REFUNDED'].map((s) => <option key={s} value={s}>{s}</option>)}
        </select>
      </Toolbar>
      <Table loading={loading} head={['Order', 'Method', 'Amount', 'Status', 'Gateway ref', 'Customer', 'Updated']}>
        {data?.items.map((p) => (
          <tr key={p.paymentId} className="border-t border-slate-100">
            <td className="px-4 py-2.5 font-mono text-xs">{p.orderNumber}</td>
            <td className="px-4 py-2.5 text-xs">{p.method}</td>
            <td className="px-4 py-2.5 text-sm font-semibold">{inr(p.amount)}</td>
            <td className="px-4 py-2.5"><Badge tone={p.status === 'SUCCEEDED' ? 'ok' : p.status === 'FAILED' ? 'bad' : p.status === 'REFUNDED' ? 'warn' : 'info'}>{p.status}</Badge>
              {p.failureReason && <p className="mt-0.5 max-w-[200px] truncate text-[11px] text-rose-500" title={p.failureReason}>{p.failureReason}</p>}</td>
            <td className="px-4 py-2.5 font-mono text-[11px] text-slate-500">{p.gatewayRef ?? '—'}</td>
            <td className="px-4 py-2.5 text-xs">{p.customerEmail}</td>
            <td className="px-4 py-2.5 text-xs text-slate-500">{when(p.updatedAt)}</td>
          </tr>
        ))}
      </Table>
      <Pager page={page} data={data} onPage={setPage} />
    </div>
  );
}

function InvoicesTab() {
  const { notify } = useApp();
  const [q, setQ] = useState('');
  const [query, setQuery] = useState('');
  const [page, setPage] = useState(0);
  const { data, loading } = useLoad<Page<InvoiceSummary>>(() => adminApi.invoices(query || undefined, page), [query, page]);
  return (
    <div className="card overflow-hidden">
      <Toolbar><SearchBox value={q} onChange={setQ} onSubmit={() => { setQuery(q); setPage(0); }} placeholder="Invoice, order or e-mail" /></Toolbar>
      <Table loading={loading} head={['Invoice', 'Order', 'Customer', 'Total', 'Status', 'Issued', 'PDF']}>
        {data?.items.map((i) => (
          <tr key={i.invoiceNumber} className="border-t border-slate-100">
            <td className="px-4 py-2.5 font-mono text-xs font-semibold">{i.invoiceNumber}</td>
            <td className="px-4 py-2.5 font-mono text-xs">{i.orderNumber}</td>
            <td className="px-4 py-2.5 text-xs">{i.customerName}<br /><span className="text-slate-400">{i.customerEmail}</span></td>
            <td className="px-4 py-2.5 text-sm font-semibold">{inr(i.total)}</td>
            <td className="px-4 py-2.5"><Badge tone={i.status === 'ISSUED' ? 'ok' : 'bad'}>{i.status}</Badge></td>
            <td className="px-4 py-2.5 text-xs text-slate-500">{when(i.issuedAt)}</td>
            <td className="px-4 py-2.5">
              <button onClick={() => adminApi.downloadInvoice(i.invoiceNumber).catch((e) => notify(e.message, 'error'))} className="text-brand-600 hover:text-brand-700" aria-label="Download PDF">
                <FileDown size={17} />
              </button>
            </td>
          </tr>
        ))}
      </Table>
      <Pager page={page} data={data} onPage={setPage} />
    </div>
  );
}

function NotificationsTab() {
  const [status, setStatus] = useState('');
  const [page, setPage] = useState(0);
  const { data, loading } = useLoad<Page<AdminNotification>>(() => adminApi.notifications(status || undefined, page), [status, page]);
  return (
    <div className="card overflow-hidden">
      <Toolbar>
        <select value={status} onChange={(e) => { setStatus(e.target.value); setPage(0); }} className="input-field !w-auto !py-1.5 text-sm">
          <option value="">All statuses</option>
          {['PENDING', 'SENT', 'FAILED'].map((s) => <option key={s} value={s}>{s}</option>)}
        </select>
      </Toolbar>
      <Table loading={loading} head={['Template', 'Recipient', 'Subject', 'Status', 'Provider', 'Created', 'Sent']}>
        {data?.items.map((n) => (
          <tr key={n.id} className="border-t border-slate-100">
            <td className="px-4 py-2.5 text-xs font-semibold">{n.template}</td>
            <td className="px-4 py-2.5 text-xs">{n.recipientEmail}</td>
            <td className="px-4 py-2.5 text-xs"><span className="line-clamp-1 max-w-[260px]" title={n.subject}>{n.subject}</span></td>
            <td className="px-4 py-2.5"><Badge tone={n.status === 'SENT' ? 'ok' : n.status === 'FAILED' ? 'bad' : 'info'}>{n.status}</Badge>
              {n.error && <p className="mt-0.5 max-w-[220px] truncate text-[11px] text-rose-500" title={n.error}>{n.error}</p>}</td>
            <td className="px-4 py-2.5 text-xs">{n.provider}</td>
            <td className="px-4 py-2.5 text-xs text-slate-500">{when(n.createdAt)}</td>
            <td className="px-4 py-2.5 text-xs text-slate-500">{when(n.sentAt)}</td>
          </tr>
        ))}
      </Table>
      <Pager page={page} data={data} onPage={setPage} />
    </div>
  );
}

/* ---------------- building blocks ---------------- */

function Stat({ icon, label, value, warn }: { icon: ReactNode; label: string; value: ReactNode; warn?: boolean }) {
  return (
    <div className="card p-4">
      <p className={`flex items-center gap-1.5 text-xs font-medium ${warn ? 'text-rose-600' : 'text-slate-500'}`}>{icon} {label}</p>
      <p className="mt-1.5 text-2xl font-extrabold text-slate-900">{value}</p>
    </div>
  );
}

function Badge({ tone, children }: { tone: 'ok' | 'bad' | 'warn' | 'info'; children: ReactNode }) {
  const cls = { ok: 'bg-teal-50 text-teal-700', bad: 'bg-rose-50 text-rose-700', warn: 'bg-amber-50 text-amber-700', info: 'bg-brand-50 text-brand-700' }[tone];
  return <span className={`rounded-full px-2 py-0.5 text-[11px] font-bold ${cls}`}>{children}</span>;
}

function Toolbar({ children }: { children: ReactNode }) {
  return <div className="flex flex-wrap items-center gap-2 border-b border-slate-100 bg-slate-50/70 p-3">{children}</div>;
}

function SearchBox({ value, onChange, onSubmit, placeholder }: { value: string; onChange: (v: string) => void; onSubmit: () => void; placeholder: string }) {
  return (
    <form onSubmit={(e) => { e.preventDefault(); onSubmit(); }} className="flex items-center gap-1.5">
      <input value={value} onChange={(e) => onChange(e.target.value)} placeholder={placeholder} className="input-field !w-56 !py-1.5 text-sm" />
      <button type="submit" className="btn-outline !px-2.5 !py-1.5" aria-label="Search"><Search size={14} /></button>
    </form>
  );
}

function Table({ head, loading, children }: { head: string[]; loading: boolean; children: ReactNode }) {
  return (
    <div className="overflow-x-auto">
      <table className="w-full min-w-[760px] text-left">
        <thead className="bg-slate-50 text-[11px] uppercase tracking-wide text-slate-500">
          <tr>{head.map((h) => <th key={h} className="px-4 py-2 font-semibold">{h}</th>)}</tr>
        </thead>
        <tbody className={loading ? 'opacity-50' : ''}>{children}</tbody>
      </table>
    </div>
  );
}

function Pager<T>({ page, data, onPage }: { page: number; data: Page<T> | null; onPage: (p: number) => void }) {
  if (!data) return null;
  const pages = Math.max(1, Math.ceil(data.total / data.size));
  return (
    <div className="flex items-center justify-between border-t border-slate-100 px-4 py-2.5 text-xs text-slate-500">
      <span>{data.total} records</span>
      <span className="flex items-center gap-2">
        <button disabled={page === 0} onClick={() => onPage(page - 1)} className="btn-outline !px-2.5 !py-1 disabled:opacity-40">Prev</button>
        {page + 1} / {pages}
        <button disabled={page + 1 >= pages} onClick={() => onPage(page + 1)} className="btn-outline !px-2.5 !py-1 disabled:opacity-40">Next</button>
      </span>
    </div>
  );
}

function Skeleton({ loading }: { loading: boolean }) {
  return loading ? <div className="h-64 animate-pulse rounded-2xl bg-slate-100" /> : <p className="text-sm text-slate-500">Nothing to show.</p>;
}
