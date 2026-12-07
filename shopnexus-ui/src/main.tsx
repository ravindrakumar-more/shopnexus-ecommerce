import { StrictMode } from 'react';
import type { ReactNode } from 'react';
import { createRoot } from 'react-dom/client';
import { Auth0Provider } from '@auth0/auth0-react';
import App from './App.tsx';
import { appConfig } from '@/config/appConfig';
import './index.css';

function AuthRoot({ children }: { children: ReactNode }) {
  if (appConfig.auth.provider !== 'auth0') return <>{children}</>;
  const { domain, clientId, audience } = appConfig.auth.auth0;
  return (
    <Auth0Provider
      domain={domain}
      clientId={clientId}
      authorizationParams={{ redirect_uri: window.location.origin, audience, scope: 'openid profile email' }}
      cacheLocation="localstorage"
      useRefreshTokens
      onRedirectCallback={(appState) => {
        window.history.replaceState({}, document.title, appState?.returnTo ?? '/');
        window.dispatchEvent(new PopStateEvent('popstate')); // let react-router pick up the new URL
      }}
    >
      {children}
    </Auth0Provider>
  );
}

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <AuthRoot>
      <App />
    </AuthRoot>
  </StrictMode>,
);
