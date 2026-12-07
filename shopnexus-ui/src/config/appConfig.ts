// Central ShopNexus configuration — every environment-specific value lives here.
// No API keys belong in code; secrets go in config or env-injected config sources.
export const appConfig = {
  appName: 'ShopNexus',
  tagline: 'Shop smarter, every day',

  // Feature flags
  flags: {
    // true  -> serve the built-in dummy catalog (no network calls)
    // false -> fetch live data from the REST provider below
    dummyData: true,
    enableReviews: true,
    enableCoupons: true,
  },

  // Product data provider (used when flags.dummyData is false)
  api: {
    // Free, key-less e-commerce APIs:
    //   'dummyjson'  -> https://dummyjson.com/docs/products  (100+ products, reviews, categories)
    //   'fakestore'  -> https://fakestoreapi.com/            (20 products, categories)
    provider: 'dummyjson' as 'dummyjson' | 'fakestore',
    baseUrl: 'https://dummyjson.com',
    timeoutMs: 8000,
  },

  // Mock payment gateway (mirrors the Stripe / Razorpay checkouts flows)
  payments: {
    mode: 'mock' as 'mock',
    gateways: ['stripe', 'razorpay'] as ('stripe' | 'razorpay')[],
    defaultGateway: 'razorpay' as 'stripe' | 'razorpay',
    currency: '₹',
    // When real keys are provisioned, set mode: 'live' and store publishable
    // keys here (read from import.meta.env, never hard-coded).
    stripePublishableKey: import.meta.env.VITE_STRIPE_PUBLISHABLE_KEY ?? '',
    razorpayKeyId: import.meta.env.VITE_RAZORPAY_KEY_ID ?? '',
  },

  auth: {
    // Mock Google sign-in. With a real Google OAuth client, set provider to
    // 'google' and put the client id in VITE_GOOGLE_CLIENT_ID (config-only).
    provider: 'mock-google' as 'mock-google' | 'google',
    googleClientId: import.meta.env.VITE_GOOGLE_CLIENT_ID ?? '',
  },

  commerce: {
    deliveryFee: 40,
    freeDeliveryThreshold: 499,
  },

  storageKeys: {
    cart: 'shopnexus.cart',
    user: 'shopnexus.user',
    orders: 'shopnexus.orders',
    reviews: 'shopnexus.reviews',
  },
} as const;
