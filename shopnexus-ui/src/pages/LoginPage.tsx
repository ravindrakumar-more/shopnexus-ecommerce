import { useEffect, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { ArrowLeft, BadgeCheck, ShieldCheck, LogIn, Crown } from 'lucide-react';
import { useApp } from '@/state/AppContext';
import { DEMO_ACCOUNTS } from '@/services/auth';
import { appConfig } from '@/config/appConfig';

export default function LoginPage() {
  const { signIn, notify, user } = useApp();
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const returnTo = params.get('returnTo') ?? '/';
  const [email, setEmail] = useState('');
  const [busy, setBusy] = useState<string | null>(null);
  const isAuth0 = appConfig.auth.provider === 'auth0';

  useEffect(() => {
    if (user) navigate(returnTo, { replace: true });
  }, [user, navigate, returnTo]);

  const go = async (addr?: string, name?: string, admin = false) => {
    setBusy(addr ?? 'auth0');
    try {
      await signIn({ email: addr, name, admin, returnTo });
      if (!isAuth0) notify(`Signed in as ${addr}`);
    } catch (e) {
      notify(e instanceof Error ? e.message : 'Sign-in failed', 'error');
      setBusy(null);
    }
  };

  return (
    <div className="flex min-h-[calc(100vh-140px)] items-center justify-center px-4 py-10">
      <div className="w-full max-w-md">
        <Link to="/" className="mb-4 inline-flex items-center gap-1.5 text-sm text-slate-500 hover:text-brand-600">
          <ArrowLeft size={15} /> Back to shopping
        </Link>
        <div className="card p-7 animate-fadeIn">
          <div className="mb-6 text-center">
            <span className="mx-auto flex h-12 w-12 items-center justify-center rounded-2xl bg-gradient-to-br from-brand-500 to-teal-500 text-white shadow-md">
              <BadgeCheck size={24} />
            </span>
            <h1 className="mt-3 text-xl font-bold text-slate-900">Sign in to {appConfig.appName}</h1>
            <p className="mt-1 text-sm text-slate-500">Shop, review and track your orders.</p>
          </div>

          {isAuth0 ? (
            <>
              <button onClick={() => go()} disabled={busy !== null} className="btn-primary w-full !py-3">
                <LogIn size={17} /> {busy ? 'Redirecting…' : 'Continue with Auth0'}
              </button>
              <p className="mt-5 flex items-start gap-2 rounded-lg bg-teal-50 p-3 text-xs leading-relaxed text-teal-800">
                <ShieldCheck size={15} className="mt-0.5 shrink-0" />
                You will be redirected to our secure Auth0 login (Google, e-mail and password). We never see your password.
              </p>
            </>
          ) : (
            <>
              <div className="space-y-2.5">
                {DEMO_ACCOUNTS.map((a) => (
                  <button
                    key={a.email}
                    onClick={() => go(a.email, a.name, a.admin)}
                    disabled={busy !== null}
                    className="flex w-full items-center gap-3 rounded-xl border border-slate-200 px-4 py-3 text-left transition-all hover:border-brand-300 hover:bg-brand-50/50 hover:shadow-sm disabled:opacity-50 active:scale-[0.99]"
                  >
                    <span className={`flex h-10 w-10 items-center justify-center rounded-full text-sm font-bold text-white ${a.admin ? 'bg-gradient-to-br from-brand-500 to-brand-700' : 'bg-gradient-to-br from-accent-400 to-accent-600'}`}>
                      {a.admin ? <Crown size={17} /> : a.name.split(' ').map((w) => w[0]).join('')}
                    </span>
                    <span className="flex-1">
                      <span className="block text-sm font-semibold text-slate-800">{a.name}{a.admin && <span className="ml-2 rounded bg-brand-50 px-1.5 py-0.5 text-[10px] font-bold uppercase text-brand-700">Admin</span>}</span>
                      <span className="block text-xs text-slate-500">{a.email}</span>
                    </span>
                    <span className="text-xs font-medium text-brand-600">{busy === a.email ? 'Signing in…' : 'Continue'}</span>
                  </button>
                ))}
              </div>

              <div className="my-5 flex items-center gap-3">
                <span className="h-px flex-1 bg-slate-200" />
                <span className="text-xs text-slate-400">or use another e-mail</span>
                <span className="h-px flex-1 bg-slate-200" />
              </div>

              <form onSubmit={(e) => { e.preventDefault(); if (email.includes('@')) go(email.trim()); }} className="flex gap-2">
                <input type="email" required value={email} onChange={(e) => setEmail(e.target.value)} placeholder="you@example.com" className="input-field flex-1" />
                <button type="submit" disabled={busy !== null} className="btn-primary shrink-0 !px-4">{busy ? '…' : 'Sign in'}</button>
              </form>

              <p className="mt-5 flex items-start gap-2 rounded-lg bg-amber-50 p-3 text-xs leading-relaxed text-amber-800">
                <ShieldCheck size={15} className="mt-0.5 shrink-0" />
                Local development login (backend profile <code>local-auth</code>). Set <code>VITE_AUTH0_DOMAIN</code> to switch to Auth0.
              </p>
            </>
          )}
        </div>
      </div>
    </div>
  );
}
