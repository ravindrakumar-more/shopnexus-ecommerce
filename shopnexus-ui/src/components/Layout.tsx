import { useState } from 'react';
import { Link, useNavigate, useLocation } from 'react-router-dom';
import { Search, ShoppingCart, Heart, ChevronDown, LogOut, Package, UserCircle2, BadgeCheck, Zap, LayoutDashboard } from 'lucide-react';
import { useApp } from '@/state/AppContext';
import { appConfig } from '@/config/appConfig';

const strip = (s: string) => s.toLowerCase().replace(/\s+/g, '-');

export function Header() {
  const { user, signOut, cartCount, categories: CATEGORIES, isAdmin } = useApp();
  const navigate = useNavigate();
  const location = useLocation();
  const params = new URLSearchParams(location.search);
  const [q, setQ] = useState(params.get('q') ?? '');
  const [menuOpen, setMenuOpen] = useState(false);
  const [catOpen, setCatOpen] = useState(false);

  const submit = (e: React.FormEvent) => {
    e.preventDefault();
    navigate(q.trim() ? `/search?q=${encodeURIComponent(q.trim())}` : '/search');
  };

  const initials = user?.initials ?? '';

  return (
    <header className="sticky top-0 z-40 bg-white/95 backdrop-blur border-b border-slate-200">
      {/* top strip */}
      <div className="hidden md:flex items-center justify-center gap-2 bg-gradient-to-r from-brand-600 via-brand-500 to-teal-600 px-4 py-1.5 text-xs font-medium text-white">
        <Zap size={12} />
        {appConfig.appName} Big Saving Days — up to 60% off | Free delivery above ₹{appConfig.commerce.freeDeliveryThreshold}
      </div>

      <div className="mx-auto flex max-w-7xl items-center gap-3 px-3 py-2.5 sm:gap-5 sm:px-5">
        <Link to="/" className="flex items-center gap-2 shrink-0">
          <span className="flex h-9 w-9 items-center justify-center rounded-xl bg-gradient-to-br from-brand-500 to-teal-500 text-white shadow-md">
            <BadgeCheck size={20} />
          </span>
          <span className="hidden text-lg font-extrabold tracking-tight text-slate-900 sm:block">
            shop<span className="text-brand-500">nexus</span>
          </span>
        </Link>

        <form onSubmit={submit} className="flex flex-1 items-center rounded-lg bg-slate-100 focus-within:bg-white focus-within:ring-2 focus-within:ring-brand-200 border border-transparent focus-within:border-brand-300 transition-all">
          <input
            value={q}
            onChange={(e) => setQ(e.target.value)}
            placeholder="Search for products, brands and more"
            className="w-full bg-transparent px-4 py-2.5 text-sm outline-none placeholder:text-slate-400"
          />
          <button type="submit" aria-label="Search" className="flex h-full items-center px-4 text-brand-500 hover:text-brand-600">
            <Search size={18} />
          </button>
        </form>

        <nav className="flex items-center gap-1 sm:gap-2">
          {user ? (
            <div className="relative">
              <button onClick={() => setMenuOpen(!menuOpen)} className="flex items-center gap-2 rounded-lg px-2 py-1.5 text-sm font-medium text-slate-700 hover:bg-slate-100">
                <span className="flex h-8 w-8 items-center justify-center rounded-full bg-gradient-to-br from-accent-400 to-accent-600 text-xs font-bold text-white">{initials}</span>
                <span className="hidden max-w-[100px] truncate lg:block">{user.name}</span>
                <ChevronDown size={14} className={`transition-transform ${menuOpen ? 'rotate-180' : ''}`} />
              </button>
              {menuOpen && (
                <div className="absolute right-0 mt-2 w-60 rounded-xl border border-slate-200 bg-white p-2 shadow-lift animate-fadeIn" onMouseLeave={() => setMenuOpen(false)}>
                  <div className="border-b border-slate-100 px-3 pb-2 pt-1.5">
                    <p className="truncate text-sm font-semibold text-slate-900">{user.name}</p>
                    <p className="truncate text-xs text-slate-500">{user.email}</p>
                  </div>
                  {isAdmin && <MenuLink icon={<LayoutDashboard size={16} />} label="Admin console" to="/admin" onGo={() => setMenuOpen(false)} />}
                  <MenuLink icon={<Package size={16} />} label="My Orders" to="/orders" onGo={() => setMenuOpen(false)} />
                  <MenuLink icon={<ShoppingCart size={16} />} label="My Cart" to="/cart" onGo={() => setMenuOpen(false)} />
                  <button onClick={() => { signOut(); setMenuOpen(false); navigate('/'); }} className="flex w-full items-center gap-2.5 rounded-lg px-3 py-2 text-sm text-slate-700 hover:bg-slate-50">
                    <LogOut size={16} /> Sign out
                  </button>
                </div>
              )}
            </div>
          ) : (
            <button onClick={() => navigate('/login')} className="btn-primary !px-4 !py-2">
              <UserCircle2 size={16} /> <span className="hidden sm:inline">Sign in</span>
            </button>
          )}

          <Link to="/cart" aria-label="Cart" className="relative flex items-center gap-2 rounded-lg px-3 py-2 text-slate-700 hover:bg-slate-100">
            <span className="relative">
              <ShoppingCart size={20} />
              {cartCount > 0 && (
                <span className="absolute -right-2 -top-2 flex h-4.5 min-w-[18px] items-center justify-center rounded-full bg-accent-500 px-1 text-[10px] font-bold text-white">
                  {cartCount}
                </span>
              )}
            </span>
            <span className="hidden text-sm font-medium lg:block">Cart</span>
          </Link>
        </nav>
      </div>

      {/* category strip */}
      <div className="relative border-t border-slate-100">
        <div className="mx-auto flex max-w-7xl items-center gap-1 overflow-x-auto px-3 py-1.5 no-scrollbar sm:px-5">
          <button onClick={() => setCatOpen(!catOpen)} className="flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-sm font-medium text-slate-600 hover:bg-slate-100 lg:hidden">
            All <ChevronDown size={13} />
          </button>
          <Link to="/" className="hidden rounded-lg px-3 py-1.5 text-sm font-medium text-slate-600 hover:bg-slate-100 lg:block">Home</Link>
          <Link to="/search" className="rounded-lg px-3 py-1.5 text-sm font-medium text-slate-600 hover:bg-slate-100">All Products</Link>
          {CATEGORIES.map((c) => (
            <Link key={c.id} to={`/category/${c.id}`} className="whitespace-nowrap rounded-lg px-3 py-1.5 text-sm text-slate-600 hover:bg-slate-100 hover:text-brand-600">
              {c.label}
            </Link>
          ))}
          <span className="ml-auto hidden items-center gap-1 rounded-full bg-teal-50 px-3 py-1 text-xs font-semibold text-teal-700 md:flex">
            <Heart size={12} className="text-teal-600" /> Free delivery above ₹{appConfig.commerce.freeDeliveryThreshold}
          </span>
        </div>
        {catOpen && (
          <div className="absolute inset-x-0 top-full z-30 border-b border-slate-200 bg-white p-3 shadow-lift lg:hidden">
            <div className="grid grid-cols-3 gap-2">
              {CATEGORIES.map((c) => (
                <Link key={c.id} to={`/category/${c.id}`} onClick={() => setCatOpen(false)} className="rounded-lg bg-slate-50 px-3 py-2 text-center text-xs font-medium text-slate-700 hover:bg-brand-50 hover:text-brand-600">
                  {c.label}
                </Link>
              ))}
            </div>
          </div>
        )}
      </div>
    </header>
  );
}

function MenuLink({ icon, label, to, onGo }: { icon: React.ReactNode; label: string; to: string; onGo: () => void }) {
  return (
    <Link to={to} onClick={onGo} className="flex items-center gap-2.5 rounded-lg px-3 py-2 text-sm text-slate-700 hover:bg-slate-50">
      {icon} {label}
    </Link>
  );
}

export function Footer() {
  const { categories: CATEGORIES } = useApp();
  return (
    <footer className="mt-12 border-t border-slate-200 bg-white">
      <div className="mx-auto grid max-w-7xl gap-8 px-5 py-10 sm:grid-cols-2 lg:grid-cols-4">
        <div>
          <div className="flex items-center gap-2">
            <span className="flex h-8 w-8 items-center justify-center rounded-lg bg-gradient-to-br from-brand-500 to-teal-500 text-white">
              <BadgeCheck size={16} />
            </span>
            <span className="text-base font-extrabold">shop<span className="text-brand-500">nexus</span></span>
          </div>
          <p className="mt-3 text-sm leading-relaxed text-slate-500">{appConfig.tagline}. A modern e-commerce experience across {CATEGORIES.length || 'many'} categories.</p>
        </div>
        <FooterCol title="Shop" links={CATEGORIES.slice(0, 4).map((c) => ({ label: c.label, to: `/category/${c.id}` }))} />
        <FooterCol title="More" links={CATEGORIES.slice(4).map((c) => ({ label: c.label, to: `/category/${c.id}` }))} />
        <div>
          <h4 className="text-sm font-semibold text-slate-900">Help</h4>
          <ul className="mt-3 space-y-2 text-sm text-slate-500">
            <li><Link to="/orders" className="hover:text-brand-600">Track orders</Link></li>
            <li><Link to="/checkout" className="hover:text-brand-600">Cart & checkout</Link></li>
            <li><span>Secure payments by PayNexus</span></li>
          </ul>
        </div>
      </div>
      <div className="border-t border-slate-100 py-4 text-center text-xs text-slate-400">
        © {new Date().getFullYear()} {appConfig.appName}. All rights reserved.
      </div>
    </footer>
  );
}

function FooterCol({ title, links }: { title: string; links: { label: string; to: string }[] }) {
  return (
    <div>
      <h4 className="text-sm font-semibold text-slate-900">{title}</h4>
      <ul className="mt-3 space-y-2 text-sm text-slate-500">
        {links.map((l) => (
          <li key={l.to + l.label}><Link to={l.to} className="hover:text-brand-600">{l.label}</Link></li>
        ))}
      </ul>
    </div>
  );
}

export function Toaster() {
  const { toasts, dismissToast } = useApp();
  return (
    <div className="pointer-events-none fixed bottom-4 right-4 z-50 flex flex-col gap-2">
      {toasts.map((t) => (
        <button
          key={t.id}
          onClick={() => dismissToast(t.id)}
          className={`pointer-events-auto animate-slideIn rounded-lg px-4 py-3 text-sm font-medium text-white shadow-lift ${
            t.kind === 'success' ? 'bg-teal-600' : t.kind === 'error' ? 'bg-rose-600' : 'bg-brand-600'
          }`}
        >
          {t.message}
        </button>
      ))}
    </div>
  );
}

export const categorySlug = strip;
