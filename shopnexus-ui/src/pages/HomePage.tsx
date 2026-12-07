import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ChevronRight, ShieldCheck, Truck, RefreshCcw, BadgePercent } from 'lucide-react';
import { productsApi } from '@/services/api';
import type { Product } from '@/types';
import { ProductCard, ProductCardSkeleton } from '@/components/ProductCard';
import { useApp } from '@/state/AppContext';

export default function HomePage() {
  const { categories: CATEGORIES } = useApp();
  const [deals, setDeals] = useState<Product[] | null>(null);
  const [topRated, setTopRated] = useState<Product[] | null>(null);

  useEffect(() => {
    let alive = true;
    productsApi.list({ sort: 'discount', size: 5 }).then((r) => alive && setDeals(r.items)).catch(() => alive && setDeals([]));
    productsApi.list({ sort: 'rating', size: 5 }).then((r) => alive && setTopRated(r.items)).catch(() => alive && setTopRated([]));
    return () => { alive = false; };
  }, []);

  return (
    <div className="mx-auto max-w-7xl px-4 py-5 sm:px-5">
      {/* hero */}
      <section className="relative overflow-hidden rounded-2xl bg-gradient-to-br from-brand-600 via-brand-500 to-teal-600 px-6 py-10 text-white sm:px-10 sm:py-14">
        <div className="absolute -right-16 -top-16 h-64 w-64 rounded-full bg-white/10" />
        <div className="absolute -bottom-20 right-32 h-56 w-56 rounded-full bg-accent-500/30" />
        <div className="relative max-w-xl">
          <span className="inline-flex items-center gap-1.5 rounded-full bg-white/15 px-3 py-1 text-xs font-semibold backdrop-blur">
            <BadgePercent size={13} /> Big Saving Days are live
          </span>
          <h1 className="mt-4 text-3xl font-extrabold leading-tight sm:text-4xl">
            Everything you love, <span className="text-accent-100">one nexus away.</span>
          </h1>
          <p className="mt-3 max-w-md text-sm leading-relaxed text-white/85 sm:text-base">
            Phones to fashion, kitchens to skincare — 30+ curated products with real photos, ratings and reviews. Free delivery on orders above ₹499.
          </p>
          <div className="mt-6 flex flex-wrap gap-3">
            <Link to="/search" className="rounded-lg bg-white px-5 py-2.5 text-sm font-bold text-brand-600 shadow-md transition hover:bg-accent-50 hover:shadow-lg active:scale-[0.98]">
              Shop all products
            </Link>
            <Link to="/category/electronics" className="rounded-lg border border-white/40 px-5 py-2.5 text-sm font-semibold text-white transition hover:bg-white/10">
              Explore electronics
            </Link>
          </div>
        </div>
      </section>

      {/* categories */}
      <section className="mt-8">
        <SectionHead title="Shop by category" link="/search" />
        <div className="mt-4 grid grid-cols-4 gap-3 sm:grid-cols-8 sm:gap-4">
          {CATEGORIES.map((c) => (
            <Link key={c.id} to={`/category/${c.id}`} className="group flex flex-col items-center gap-2">
              <span className="h-16 w-16 overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm transition-all group-hover:-translate-y-0.5 group-hover:border-brand-300 group-hover:shadow-lift sm:h-20 sm:w-20">
                <img src={c.image} alt={c.label} loading="lazy" className="h-full w-full object-cover transition-transform group-hover:scale-110" />
              </span>
              <span className="text-center text-xs font-medium text-slate-600 group-hover:text-brand-600">{c.label}</span>
            </Link>
          ))}
        </div>
      </section>

      {/* deals */}
      <Section title="Deals of the day" link="/search" deals={deals} />

      {/* perks */}
      <section className="mt-8 grid grid-cols-2 gap-3 lg:grid-cols-4">
        <Perk icon={<Truck size={18} />} title="Free delivery" sub="On orders above ₹499" />
        <Perk icon={<RefreshCcw size={18} />} title="7-day returns" sub="No questions asked" />
        <Perk icon={<ShieldCheck size={18} />} title="Secure payments" sub="Stripe & Razorpay" />
        <Perk icon={<BadgePercent size={18} />} title="Daily deals" sub="Up to 60% off" />
      </section>

      {/* top rated */}
      <Section title="Top rated picks" link="/search" deals={topRated} />
    </div>
  );
}

function SectionHead({ title, link }: { title: string; link: string }) {
  return (
    <div className="flex items-center justify-between">
      <h2 className="text-lg font-bold text-slate-900 sm:text-xl">{title}</h2>
      <Link to={link} className="flex items-center text-sm font-semibold text-brand-600 hover:text-brand-700">
        View all <ChevronRight size={16} />
      </Link>
    </div>
  );
}

function Section({ title, link, deals }: { title: string; link: string; deals: Product[] | null }) {
  return (
    <section className="mt-8">
      <SectionHead title={title} link={link} />
      <div className="mt-4 grid grid-cols-2 gap-3 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 sm:gap-4">
        {deals === null
          ? Array.from({ length: 5 }).map((_, i) => <ProductCardSkeleton key={i} />)
          : deals.map((p) => <ProductCard key={p.id} product={p} />)}
      </div>
    </section>
  );
}

function Perk({ icon, title, sub }: { icon: React.ReactNode; title: string; sub: string }) {
  return (
    <div className="card flex items-center gap-3 p-4">
      <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-teal-50 text-teal-600">{icon}</span>
      <span>
        <span className="block text-sm font-semibold text-slate-800">{title}</span>
        <span className="block text-xs text-slate-500">{sub}</span>
      </span>
    </div>
  );
}
