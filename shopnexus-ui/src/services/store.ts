import { appConfig } from '@/config/appConfig';
import type { Address, CartItem, Order } from '@/types';
import { productsApi } from './api';

function load<T>(key: string, fallback: T): T {
  try {
    const raw = localStorage.getItem(key);
    return raw ? (JSON.parse(raw) as T) : fallback;
  } catch {
    return fallback;
  }
}

function save<T>(key: string, value: T) {
  localStorage.setItem(key, JSON.stringify(value));
}

/* ---------------- cart ---------------- */

export const cartService = {
  load(): CartItem[] {
    return load<CartItem[]>(appConfig.storageKeys.cart, []);
  },
  save(items: CartItem[]) {
    save(appConfig.storageKeys.cart, items);
  },
};

/* ---------------- orders ---------------- */

export const orderService = {
  list(userId: string): Order[] {
    return load<Order[]>(`${appConfig.storageKeys.orders}.${userId}`, []);
  },
  save(userId: string, orders: Order[]) {
    save(`${appConfig.storageKeys.orders}.${userId}`, orders);
  },
};

/* ---------------- mock payment gateway ---------------- */
// Simulates the Stripe / Razorpay checkout hand-off: builds an order token,
// "opens" a gateway sheet, then returns a payment id after a processing delay.

export interface PaymentResult {
  success: boolean;
  paymentId?: string;
  error?: string;
}

export function createPaymentToken(orderAmount: number, gateway: string): string {
  return `${gateway === 'stripe' ? 'pi' : 'pay'}_mock_${orderAmount}_${Date.now().toString(36)}`;
}

export async function processPayment(orderAmount: number, gateway: string, token: string): Promise<PaymentResult> {
  // Mock charge confirmation — replace with the gateway SDK call when going live.
  await new Promise((r) => setTimeout(r, 1400));
  if (!token || orderAmount <= 0) {
    return { success: false, error: 'Payment could not be processed. Please try again.' };
  }
  const prefix = gateway === 'stripe' ? 'pi' : 'pay';
  return { success: true, paymentId: `${prefix}_${Math.random().toString(36).slice(2, 12)}${Date.now().toString(36).slice(-4)}` };
}

export async function placeOrder(opts: {
  userId: string;
  cart: CartItem[];
  address: Address;
  gateway: string;
  discount: number;
}): Promise<Order> {
  const items = await Promise.all(
    opts.cart.map(async (ci) => {
      const prod = await productsApi.get(ci.productId);
      return { ci, prod };
    }),
  );
  const valid = items.filter((x): x is { ci: CartItem; prod: NonNullable<Awaited<ReturnType<typeof productsApi.get>>> } => x.prod !== null);
  if (valid.length === 0) throw new Error('Cart is empty or products unavailable');

  const lines = valid.map(({ ci, prod }) => ({
    productId: prod.id,
    title: prod.title,
    price: prod.price,
    qty: ci.qty,
    image: prod.images[0],
  }));
  const itemsTotal = lines.reduce((s, l) => s + l.price * l.qty, 0);
  const deliveryFee = itemsTotal >= appConfig.commerce.freeDeliveryThreshold ? 0 : appConfig.commerce.deliveryFee;
  const total = Math.max(0, itemsTotal + deliveryFee - opts.discount);

  const token = createPaymentToken(total, opts.gateway);
  const result = await processPayment(total, opts.gateway, token);
  if (!result.success || !result.paymentId) throw new Error(result.error ?? 'Payment failed');

  const order: Order = {
    id: `SN${Date.now().toString(36).toUpperCase()}`,
    items: lines,
    itemsTotal,
    deliveryFee,
    discount: opts.discount,
    total,
    gateway: opts.gateway,
    paymentId: result.paymentId,
    status: 'confirmed',
    placedAt: new Date().toISOString(),
    address: opts.address,
  };

  const existing = orderService.list(opts.userId);
  orderService.save(opts.userId, [order, ...existing]);
  return order;
}
