import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ArrowLeft, BadgeCheck, ShieldCheck } from 'lucide-react';
import { useApp } from '@/state/AppContext';
import { authService } from '@/services/auth';
import { appConfig } from '@/config/appConfig';

const GoogleG = (
  <svg width="18" height="18" viewBox="0 0 24 24">
    <path fill="#4285F4" d="M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92a5.06 5.06 0 0 1-2.2 3.32v2.77h3.57c2.08-1.92 3.27-4.74 3.27-8.1z" />
    <path fill="#34A853" d="M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z" />
    <path fill="#FBBC05" d="M5.84 14.1c-.22-.66-.35-1.36-.35-2.1s.13-1.44.35-2.1V7.06H2.18A10.96 10.96 0 0 0 1 12c0 1.77.43 3.45 1.18 4.94l3.66-2.84z" />
    <path fill="#EA4335" d="M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.06l3.66 2.84c.87-2.6 3.3-4.52 6.16-4.52z" />
  </svg>
);

export default function LoginPage() {
  const { signIn, notify } = useApp();
  const navigate = useNavigate();
  const accounts = authService.suggestedAccounts();
  const [email, setEmail] = useState('');
  const [busy, setBusy] = useState<string | null>(null);

  const go = (addr: string) => {
    setBusy(addr);
    setTimeout(() => {
      signIn(addr);
      notify(`Signed in as ${addr}`);
      navigate('/');
    }, 650);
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
            <p className="mt-1 text-sm text-slate-500">Continue with your Google Account to shop, review and track orders.</p>
          </div>

          <div className="space-y-2.5">
            {accounts.map((a) => (
              <button
                key={a.email}
                onClick={() => go(a.email)}
                disabled={busy !== null}
                className="flex w-full items-center gap-3 rounded-xl border border-slate-200 px-4 py-3 text-left transition-all hover:border-brand-300 hover:bg-brand-50/50 hover:shadow-sm disabled:opacity-50 active:scale-[0.99]"
              >
                <span className="flex h-10 w-10 items-center justify-center rounded-full bg-gradient-to-br from-accent-400 to-accent-600 text-sm font-bold text-white">
                  {a.name.split(' ').map((w) => w[0]).join('')}
                </span>
                <span className="flex-1">
                  <span className="block text-sm font-semibold text-slate-800">{a.name}</span>
                  <span className="block text-xs text-slate-500">{a.email}</span>
                </span>
                <span className="text-xs font-medium text-brand-600">{busy === a.email ? 'Signing in…' : 'Continue'}</span>
              </button>
            ))}
          </div>

          <div className="my-5 flex items-center gap-3">
            <span className="h-px flex-1 bg-slate-200" />
            <span className="text-xs text-slate-400">or use another account</span>
            <span className="h-px flex-1 bg-slate-200" />
          </div>

          <form
            onSubmit={(e) => { e.preventDefault(); if (email.includes('@')) go(email); }}
            className="flex gap-2"
          >
            <input
              type="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="you@gmail.com"
              className="input-field flex-1"
            />
            <button type="submit" disabled={busy !== null} className="btn-primary shrink-0 !px-4">
              {GoogleG}
              {busy ? '…' : 'Sign in'}
            </button>
          </form>

          <p className="mt-5 flex items-start gap-2 rounded-lg bg-teal-50 p-3 text-xs leading-relaxed text-teal-800">
            <ShieldCheck size={15} className="mt-0.5 shrink-0" />
            This is a mock Google sign-in for the demo. The real OAuth client id is wired through configuration only — no keys are stored in code.
          </p>
        </div>
      </div>
    </div>
  );
}
