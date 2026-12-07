import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import type { ReactNode } from 'react';
import { appConfig } from '@/config/appConfig';
import { authService } from '@/services/auth';
import { cartService } from '@/services/store';
import type { CartItem, User } from '@/types';

export interface Toast {
  id: number;
  message: string;
  kind: 'success' | 'error' | 'info';
}

interface AppState {
  user: User | null;
  signIn: (email: string) => User;
  signOut: () => void;
  cart: CartItem[];
  cartCount: number;
  cartQty: (productId: string) => number;
  addToCart: (productId: string, qty?: number) => void;
  removeFromCart: (productId: string) => void;
  setQty: (productId: string, qty: number) => void;
  clearCart: () => void;
  toasts: Toast[];
  notify: (message: string, kind?: Toast['kind']) => void;
  dismissToast: (id: number) => void;
}

const Ctx = createContext<AppState | null>(null);

export function AppProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(() => authService.current());
  const [cart, setCart] = useState(() => cartService.load());
  const [toasts, setToasts] = useState<Toast[]>([]);

  useEffect(() => {
    if (appConfig.flags.dummyData) {
      document.title = `${appConfig.appName} — ${appConfig.tagline} [Dummy Data]`;
    } else {
      document.title = `${appConfig.appName} — Live API`;
    }
  }, []);

  const notify = useCallback((message: string, kind: Toast['kind'] = 'success') => {
    const id = Date.now() + Math.random();
    setToasts((t) => [...t, { id, message, kind }]);
    setTimeout(() => setToasts((t) => t.filter((x) => x.id !== id)), 3200);
  }, []);

  const dismissToast = useCallback((id: number) => {
    setToasts((t) => t.filter((x) => x.id !== id));
  }, []);

  const signIn = useCallback((email: string) => {
    const u = authService.signIn(email);
    setUser(u);
    return u;
  }, []);

  const signOut = useCallback(() => {
    authService.signOut();
    setUser(null);
  }, []);

  const persist = useCallback((items: typeof cart) => {
    setCart(items);
    cartService.save(items);
  }, []);

  const addToCart = useCallback((productId: string, qty = 1) => {
    persist((prev => {
      const next = [...cart];
      const existing = next.find((ci) => ci.productId === productId);
      if (existing) existing.qty += qty;
      else next.push({ productId, qty });
      return next;
    })());
  }, [cart, persist]);

  const removeFromCart = useCallback((productId: string) => {
    persist(cart.filter((ci) => ci.productId !== productId));
  }, [cart, persist]);

  const setQty = useCallback((productId: string, qty: number) => {
    if (qty <= 0) return removeFromCart(productId);
    persist(cart.map((ci) => (ci.productId === productId ? { ...ci, qty } : ci)));
  }, [cart, persist, removeFromCart]);

  const clearCart = useCallback(() => persist([]), [persist]);

  const value = useMemo<AppState>(() => ({
    user, signIn, signOut,
    cart,
    cartCount: cart.reduce((s, ci) => s + ci.qty, 0),
    cartQty: (id) => cart.find((ci) => ci.productId === id)?.qty ?? 0,
    addToCart, removeFromCart, setQty, clearCart,
    toasts, notify, dismissToast,
  }), [user, signIn, signOut, cart, addToCart, removeFromCart, setQty, clearCart, toasts, notify, dismissToast]);

  return <Ctx.Provider value={value}>{children}</Ctx.Provider>;
}

export function useApp(): AppState {
  const ctx = useContext(Ctx);
  if (!ctx) throw new Error('useApp must be used inside AppProvider');
  return ctx;
}

export const itemsCount = (cart: { qty: number }[]) => cart.reduce((s, ci) => s + ci.qty, 0);
