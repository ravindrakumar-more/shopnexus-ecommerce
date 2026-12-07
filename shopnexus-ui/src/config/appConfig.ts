// Central ShopNexus UI configuration. Environment-specific values come from Vite env variables
// (see shopnexus-ui/.env.example). Never put secrets here — everything in this file ships to the browser.
const env = import.meta.env;

const auth0Domain = env.VITE_AUTH0_DOMAIN ?? '';

export const appConfig = {
  appName: 'ShopNexus',
  tagline: 'Shop smarter, every day',

  flags: {
    enableReviews: true,
  },

  api: {
    // Empty = same origin (Vite dev proxy / nginx forwards /api to the Spring Boot backend).
    baseUrl: (env.VITE_API_BASE_URL ?? '').replace(/\/$/, ''),
    timeoutMs: 15000,
  },

  auth: {
    // 'auth0' when an Auth0 domain is configured, otherwise the backend's local-auth dev tokens.
    provider: (auth0Domain ? 'auth0' : 'local') as 'auth0' | 'local',
    auth0: {
      domain: auth0Domain,
      clientId: env.VITE_AUTH0_CLIENT_ID ?? '',
      audience: env.VITE_AUTH0_AUDIENCE ?? 'https://api.shopnexus.app',
    },
  },

  payments: {
    currency: '₹',
    defaultMethod: 'PAYNEXUS' as 'PAYNEXUS' | 'COD',
  },

  commerce: {
    deliveryFee: 40,
    freeDeliveryThreshold: 499,
  },

  storageKeys: {
    guestCart: 'shopnexus.guestCart',
    localToken: 'shopnexus.localToken',
  },
} as const;
