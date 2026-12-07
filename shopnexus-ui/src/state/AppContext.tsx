import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import type { ReactNode } from 'react';
import { appConfig } from '@/config/appConfig';
import { useAuthAdapter } from '@/services/auth';
import type { AuthAdapter } from '@/services/auth';
import { cartApi, meApi, productsApi } from '@/services/api';
import type { CartView } from '@/services/api';
import { configureAuth } from '@/services/http';
import type { CartItem, Category, User } from '@/types';

export interface Toast {
  id: number;
  message: string;
  kind: 'success' | 'error' | 'info';
}

interface AppState {
  authReady: boolean;
  user: User | null;
  isAdmin: boolean;
  signIn: AuthAdapter['login'];
  signOut: () => void;
  refreshUser: () => Promise<void>;
  categories: Category[];
  categoryLabel: (id: string) => string;
  cart: CartItem[];
  cartCount: number;
  cartQty: (productId: string) => number;
  addToCart: (productId: string, qty?: number) => Promise<boolean>;
  removeFromCart: (productId: string) => Promise<void>;
  setQty: (productId: string, qty: number) => Promise<void>;
  clearCart: () => Promise<void>;
  reloadCart: () => Promise<void>;
  toasts: Toast[];
  notify: (message: string, kind?: Toast['kind']) => void;
  dismissToast: (id: number) => void;
}

const Ctx = createContext<AppState | null>(null);

const loadGuestCart = (): CartItem[] => {
  try {
    return JSON.parse(localStorage.getItem(appConfig.storageKeys.guestCart) ?? '[]') as CartItem[];
  } catch {
    return [];
  }
};
const saveGuestCart = (items: CartItem[]) => localStorage.setItem(appConfig.storageKeys.guestCart, JSON.stringify(items));
const toItems = (v: CartView): CartItem[] => v.items.map((i) => ({ productId: String(i.productId), qty: i.qty }));

export function AppProvider({ children }: { children: ReactNode }) {
  const auth = useAuthAdapter();
  const [user, setUser] = useState<User | null>(null);
  const [userLoaded, setUserLoaded] = useState(false);
  const [cart, setCart] = useState<CartItem[]>(loadGuestCart);
  const [categories, setCategories] = useState<Category[]>([]);
  const [toasts, setToasts] = useState<Toast[]>([]);
  const synced = useRef(false);

  const notify = useCallback((message: string, kind: Toast['kind'] = 'success') => {
    const id = Date.now() + Math.random();
    setToasts((t) => [...t, { id, message, kind }]);
    setTimeout(() => setToasts((t) => t.filter((x) => x.id !== id)), 3600);
  }, []);

  const dismissToast = useCallback((id: number) => setToasts((t) => t.filter((x) => x.id !== id)), []);

  // every API call asks the active auth adapter for a fresh token
  configureAuth(auth.getToken, () => {
    if (auth.authenticated) notify('Your session expired, please sign in again', 'error');
  });

  useEffect(() => {
    document.title = `${appConfig.appName} — ${appConfig.tagline}`;
    productsApi.categories().then(setCategories).catch(() => setCategories([]));
  }, []);

  /* ---------- user session ---------- */
  const refreshUser = useCallback(async () => {
    setUser(await meApi.get());
  }, []);

  useEffect(() => {
    if (!auth.ready) return;
    if (!auth.authenticated) {
      setUser(null);
      setUserLoaded(true);
      synced.current = false;
      setCart(loadGuestCart());
      return;
    }
    let alive = true;
    (async () => {
      try {
        // keep the stored profile in sync with the identity provider (Auth0 ID token)
        const me = auth.profile && !synced.current ? await meApi.syncProfile(auth.profile) : await meApi.get();
        synced.current = true;
        if (!alive) return;
        setUser(me);
        // move anything added while signed out into the account cart
        const guest = loadGuestCart();
        const server = guest.length ? await cartApi.merge(guest) : await cartApi.get();
        if (guest.length) saveGuestCart([]);
        if (alive) setCart(toItems(server));
      } catch (e) {
        if (alive) notify(e instanceof Error ? e.message : 'Could not load your account', 'error');
      } finally {
        if (alive) setUserLoaded(true);
      }
    })();
    return () => { alive = false; };
  }, [auth.ready, auth.authenticated, auth.profile, notify]);

  const signOut = useCallback(() => {
    auth.logout();
    setUser(null);
    setCart([]);
    saveGuestCart([]);
  }, [auth]);

  /* ---------- cart: server-side when signed in, browser storage for guests ---------- */
  const mutateGuest = useCallback((fn: (items: CartItem[]) => CartItem[]) => {
    setCart((prev) => {
      const next = fn(prev).filter((i) => i.qty > 0).map((i) => ({ ...i, qty: Math.min(i.qty, 10) }));
      saveGuestCart(next);
      return next;
    });
  }, []);

  const run = useCallback(async (call: () => Promise<CartView>) => {
    try {
      setCart(toItems(await call()));
      return true;
    } catch (e) {
      notify(e instanceof Error ? e.message : 'Cart update failed', 'error');
      return false;
    }
  }, [notify]);

  const addToCart = useCallback(async (productId: string, qty = 1) => {
    if (!user) {
      mutateGuest((items) => {
        const existing = items.find((i) => i.productId === productId);
        return existing
          ? items.map((i) => (i.productId === productId ? { ...i, qty: i.qty + qty } : i))
          : [...items, { productId, qty }];
      });
      return true;
    }
    return run(() => cartApi.add(productId, qty));
  }, [user, mutateGuest, run]);

  const removeFromCart = useCallback(async (productId: string) => {
    if (!user) return mutateGuest((items) => items.filter((i) => i.productId !== productId));
    await run(() => cartApi.remove(productId));
  }, [user, mutateGuest, run]);

  const setQty = useCallback(async (productId: string, qty: number) => {
    if (!user) return mutateGuest((items) => items.map((i) => (i.productId === productId ? { ...i, qty } : i)));
    await run(() => cartApi.setQty(productId, Math.max(0, qty)));
  }, [user, mutateGuest, run]);

  const clearCart = useCallback(async () => {
    if (user) await cartApi.clear().catch(() => undefined);
    mutateGuest(() => []);
  }, [user, mutateGuest]);

  const reloadCart = useCallback(async () => {
    if (user) await run(() => cartApi.get());
  }, [user, run]);

  const labels = useMemo(() => Object.fromEntries(categories.map((c) => [c.id, c.label])), [categories]);

  const value = useMemo<AppState>(() => ({
    authReady: auth.ready && userLoaded,
    user,
    isAdmin: user?.role === 'ADMIN',
    signIn: auth.login,
    signOut,
    refreshUser,
    categories,
    categoryLabel: (id) => labels[id] ?? id,
    cart,
    cartCount: cart.reduce((s, ci) => s + ci.qty, 0),
    cartQty: (id) => cart.find((ci) => ci.productId === id)?.qty ?? 0,
    addToCart, removeFromCart, setQty, clearCart, reloadCart,
    toasts, notify, dismissToast,
  }), [auth.ready, auth.login, userLoaded, user, signOut, refreshUser, categories, labels, cart, addToCart,
    removeFromCart, setQty, clearCart, reloadCart, toasts, notify, dismissToast]);

  return <Ctx.Provider value={value}>{children}</Ctx.Provider>;
}

export function useApp(): AppState {
  const ctx = useContext(Ctx);
  if (!ctx) throw new Error('useApp must be used inside AppProvider');
  return ctx;
}
