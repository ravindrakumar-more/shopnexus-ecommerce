import { useEffect, useRef, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { CheckCircle2, XCircle } from 'lucide-react';
import { paymentsApi } from '@/services/api';
import type { PaymentStatus } from '@/services/api';
import { useApp } from '@/state/AppContext';

/**
 * PayNexus hosted checkout redirects here:
 * /checkout/return?paynexus_session_id=…&paynexus_payment_id=…&paynexus_order_id=…&status=…&paynexus_signature=…
 * The backend verifies the signature and re-reads the payment from PayNexus before confirming the order.
 */
export default function CheckoutReturnPage() {
  const [params] = useSearchParams();
  const { user, authReady, reloadCart } = useApp();
  const [result, setResult] = useState<PaymentStatus | null>(null);
  const [error, setError] = useState<string | null>(null);
  const sent = useRef(false);

  useEffect(() => {
    if (!authReady || !user || sent.current) return;
    sent.current = true;
    paymentsApi
      .callback({
        sessionId: params.get('paynexus_session_id') ?? '',
        paymentId: params.get('paynexus_payment_id') ?? '',
        orderId: params.get('paynexus_order_id') ?? '',
        status: params.get('status') ?? '',
        signature: params.get('paynexus_signature') ?? '',
      })
      .then((r) => { setResult(r); reloadCart(); })
      .catch((e) => setError(e instanceof Error ? e.message : 'Could not verify the payment'));
  }, [authReady, user, params, reloadCart]);

  if (!authReady) return <div className="mx-auto max-w-md px-5 py-20"><div className="h-40 animate-pulse rounded-2xl bg-slate-100" /></div>;
  if (!user) return <div className="mx-auto max-w-md px-5 py-20 text-center"><Link to="/login" className="btn-primary">Sign in to continue</Link></div>;

  const ok = result?.status === 'SUCCEEDED';
  const orderNumber = result?.orderNumber ?? params.get('paynexus_order_id');

  return (
    <div className="mx-auto max-w-lg px-5 py-14 text-center animate-fadeIn">
      {!result && !error ? (
        <>
          <span className="mx-auto block h-10 w-10 animate-spin rounded-full border-4 border-brand-100 border-t-brand-500" />
          <p className="mt-4 text-sm text-slate-500">Verifying your payment with PayNexus…</p>
        </>
      ) : (
        <>
          <span className={`mx-auto flex h-20 w-20 items-center justify-center rounded-full ${ok ? 'bg-teal-50' : 'bg-rose-50'}`}>
            {ok ? <CheckCircle2 size={44} className="text-teal-600" /> : <XCircle size={44} className="text-rose-600" />}
          </span>
          <h1 className="mt-5 text-2xl font-extrabold text-slate-900">{ok ? 'Payment successful!' : 'Payment not completed'}</h1>
          <p className="mt-2 text-sm text-slate-500">
            {ok ? `Order ${orderNumber} is confirmed. Your invoice will arrive by e-mail.` : error ?? result?.failureReason ?? 'No money was taken. Your items are still in the cart.'}
          </p>
          <div className="mt-6 flex justify-center gap-3">
            {orderNumber && <Link to={`/orders/${orderNumber}`} className="btn-primary">View order</Link>}
            <Link to={ok ? '/' : '/cart'} className="btn-outline">{ok ? 'Keep shopping' : 'Back to cart'}</Link>
          </div>
        </>
      )}
    </div>
  );
}
