import { useCallback, useEffect, useMemo, useState } from 'react';
import { useAuth0 } from '@auth0/auth0-react';
import { appConfig } from '@/config/appConfig';
import { api } from './http';

/**
 * One interface over the two login mechanisms:
 *  - Auth0 (production): Universal Login (Google, email/password, ...) → access token for the API audience
 *  - local (development): the backend's local-auth profile mints tokens for any e-mail
 */
export interface AuthAdapter {
  ready: boolean;
  authenticated: boolean;
  getToken: () => Promise<string | null>;
  login: (opts?: { email?: string; name?: string; admin?: boolean; returnTo?: string }) => Promise<void>;
  logout: () => void;
  /** Profile from the identity provider's ID token (Auth0 only) — synced to the backend. */
  profile: { name?: string; email?: string; picture?: string } | null;
}

function useAuth0Adapter(): AuthAdapter {
  const { isLoading, isAuthenticated, getAccessTokenSilently, loginWithRedirect, logout, user } = useAuth0();

  const getToken = useCallback(async () => {
    if (!isAuthenticated) return null;
    try {
      return (await getAccessTokenSilently()) ?? null;
    } catch {
      return null;
    }
  }, [isAuthenticated, getAccessTokenSilently]);

  const profile = useMemo(
    () => (user ? { name: user.name, email: user.email, picture: user.picture } : null),
    [user],
  );

  return {
    ready: !isLoading,
    authenticated: isAuthenticated,
    getToken,
    login: async (opts) => {
      await loginWithRedirect({ appState: { returnTo: opts?.returnTo ?? window.location.pathname } });
    },
    logout: () => logout({ logoutParams: { returnTo: window.location.origin } }),
    profile,
  };
}

function useLocalAdapter(): AuthAdapter {
  const key = appConfig.storageKeys.localToken;
  const [token, setToken] = useState<string | null>(() => localStorage.getItem(key));

  useEffect(() => {
    if (token) localStorage.setItem(key, token);
    else localStorage.removeItem(key);
  }, [token, key]);

  const getToken = useCallback(async () => token, [token]);

  return {
    ready: true,
    authenticated: !!token,
    getToken,
    login: async (opts) => {
      if (!opts?.email) throw new Error('E-mail is required');
      const res = await api<{ accessToken: string }>('/api/dev/token', {
        method: 'POST',
        auth: false,
        body: { email: opts.email, name: opts.name, admin: !!opts.admin },
      });
      localStorage.setItem(key, res.accessToken);
      setToken(res.accessToken);
    },
    logout: () => setToken(null),
    profile: null,
  };
}

/** Chosen once at module load (config is static), so hook order never changes. */
export const useAuthAdapter: () => AuthAdapter =
  appConfig.auth.provider === 'auth0' ? useAuth0Adapter : useLocalAdapter;

/** Demo accounts offered on the local login screen. */
export const DEMO_ACCOUNTS = [
  { email: 'demo.user@gmail.com', name: 'Demo User', admin: false },
  { email: 'aarav.kapoor@gmail.com', name: 'Aarav Kapoor', admin: false },
  { email: 'admin@shopnexus.app', name: 'Store Admin', admin: true },
];
