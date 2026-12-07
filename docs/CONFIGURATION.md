# Configuration and credentials

This page lists every setting ShopNexus reads: which file it goes in, what it does, and where to get the value.
**Secrets go only into git-ignored files** (`.env`, `shopnexus-ui/.env.local`) or your hosting provider's
secret store. The committed `*.env.example` files are templates.

## 1. Which file to edit

| File | Committed? | Used by | When |
|---|---|---|---|
| `.env.example` → **`.env`** (repo root) | `.env` is ignored | `docker compose` (root) **and** the Spring Boot API, which imports `./.env` and `../.env` | Always. This is the main file. |
| `shopnexus-ui/.env.example` → **`shopnexus-ui/.env.local`** | ignored | Vite dev server (`npm run dev`) | Only when you run the UI with `npm run dev` and want Auth0 |
| `shopnexus-api/src/main/resources/application.yml` | yes | API | Defaults only. Every value is `${ENV_VAR:default}`, so **don't put secrets here** |
| `shopnexus-api/src/main/resources/application-local-auth.yml` | yes | API with the `local-auth` profile | Dev-only login settings |
| `docker-compose.yml` | yes | Docker | Maps `.env` values into containers. Normally no edits are needed. |

```bash
cp .env.example .env                                  # then edit .env
cp shopnexus-ui/.env.example shopnexus-ui/.env.local  # only for npm run dev with Auth0
```

> When you run the API from the IDE, `.env` values work as `${...}` placeholders, but **profiles** are not read
> from it. Set `SPRING_PROFILES_ACTIVE=local-auth` in the run configuration, or use
> `./mvnw spring-boot:run -Dspring-boot.run.profiles=local-auth`.

## 2. Credentials you need to obtain

| Credential | Variable(s) in `.env` | Required? | Where to get it |
|---|---|---|---|
| Auth0 tenant issuer | `AUTH0_ISSUER_URI` | For real login | Auth0 dashboard → Applications → *your SPA* → Settings → Domain → `https://<domain>/` (trailing slash) |
| Auth0 API audience | `AUTH0_AUDIENCE` | For real login | Auth0 → Applications → APIs → *ShopNexus API* → Identifier |
| Auth0 SPA client | `VITE_AUTH0_DOMAIN`, `VITE_AUTH0_CLIENT_ID` | For real login | Auth0 → Applications → *ShopNexus Web* → Domain / Client ID (public values) |
| PayNexus merchant keys | `PAYNEXUS_API_KEY` (`pk_test_…`), `PAYNEXUS_API_SECRET` (`sk_test_…`), `PAYNEXUS_WEBHOOK_SECRET` (`whsec_…`) | Only with `PAYNEXUS_MODE=live` | PayNexus → Dashboard → Developer / API → apply → (admin approves) → **Generate API keys**. Secrets are shown once. |
| Brevo API key | `BREVO_API_KEY` (`xkeysib-…`) | To send real e-mail | Brevo → *profile menu* → **SMTP & API** → API Keys → Generate |
| Brevo sender | `BREVO_SENDER_EMAIL` | With the API key | Brevo → **Senders, Domains & Dedicated IPs** → add and verify the address |
| Database password | `POSTGRES_PASSWORD` (Docker) / `DB_PASSWORD` (API) | Yes (change it outside local dev) | You choose it, or your managed Postgres provider gives it to you |
| Redis URL | `REDIS_URL` | Yes | `redis://host:6379`, or `rediss://default:<password>@host:port` for managed Redis |
| Dev login secret | `DEV_JWT_SECRET` | Only with the `local-auth` profile | Any random string of 32+ characters (`openssl rand -hex 32`) |
| Grafana admin | `GRAFANA_ADMIN_USER`, `GRAFANA_ADMIN_PASSWORD` | Docker stack | You choose them (default `admin` / `admin`) |

Without any of these, the app still runs end to end: `local-auth` login, the PayNexus **simulator**, and
e-mails written to the log and the admin **Notifications** tab.

## 3. Every environment variable

### API (Spring Boot)

| Variable | Default | Purpose |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | *(none)*, `local-auth` in Docker | `local-auth` enables the built-in dev login. Leave it unset or `default` for Auth0. |
| `PORT` | `8081` | HTTP port (8081 so it can run next to PayNexus on 8080) |
| `DB_URL` | `jdbc:postgresql://localhost:5432/shopnexus` | JDBC URL of the single PostgreSQL database |
| `DB_USERNAME` / `DB_PASSWORD` | `shopnexus` / `shopnexus` | Database credentials |
| `DB_POOL_SIZE` | `10` | Hikari max pool size |
| `REDIS_URL` | `redis://localhost:6379` | Redis for caching |
| `SEARCH_ENGINE` | `postgres` | `postgres` or `elasticsearch` |
| `ELASTICSEARCH_URL` / `_USERNAME` / `_PASSWORD` | `http://localhost:9200` | Only used when `SEARCH_ENGINE=elasticsearch` |
| `ELASTICSEARCH_HEALTH_ENABLED` | `false` | Include Elasticsearch in `/actuator/health` |
| `AUTH0_ISSUER_URI` | `https://example.auth0.com/` | Token issuer (validated) |
| `AUTH0_AUDIENCE` | `https://api.shopnexus.app` | Token audience (validated) |
| `AUTH0_CLAIM_NAMESPACE` | `https://shopnexus.app/` | Prefix of the custom claims added by the Auth0 Action |
| `ADMIN_EMAILS` | *(empty)*, `admin@shopnexus.app` with `local-auth` | Comma-separated. These users become ADMIN on first sign-in. |
| `DEV_JWT_SECRET` | built-in value with `local-auth` | HMAC key for dev tokens (32+ chars) |
| `APP_PUBLIC_URL` | `http://localhost:5173` | Storefront URL used in e-mail links and the default PayNexus callback |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173,…4173,…3000` | Browser origins allowed to call the API directly |
| `PAYNEXUS_MODE` | `simulator` | `simulator` (in-process sandbox) or `live` |
| `PAYNEXUS_BASE_URL` | `http://localhost:8080/gateway/v1` | PayNexus Gateway API |
| `PAYNEXUS_API_KEY` / `PAYNEXUS_API_SECRET` | *(empty)* | Sent as `X-API-KEY` / `X-API-SECRET` (server side only) |
| `PAYNEXUS_WEBHOOK_SECRET` | *(empty)* | Verifies callback redirects and webhooks (HMAC-SHA256) |
| `PAYNEXUS_CALLBACK_URL` | `${APP_PUBLIC_URL}/checkout/return` | Must be on the host registered in PayNexus |
| `PAYMENT_WINDOW` | `PT30M` | Unpaid online orders are cancelled and their stock released after this |
| `BREVO_API_KEY` | *(empty)* | Empty means e-mails are only logged |
| `BREVO_SENDER_EMAIL` / `BREVO_SENDER_NAME` | *(empty)* / `ShopNexus` | Verified Brevo sender |
| `INVOICE_SELLER_NAME` / `_ADDRESS` / `_EMAIL` | ShopNexus defaults | Printed on invoice PDFs |
| `DOCKER_COMPOSE_ENABLED` | `false` | `true` makes Spring Boot start `shopnexus-api/compose.yaml` itself |

### UI (Vite, public, baked in at build time)

| Variable | Default | Purpose |
|---|---|---|
| `VITE_AUTH0_DOMAIN` | *(empty)* | Empty means the local-auth login screen; set it to switch to Auth0 Universal Login |
| `VITE_AUTH0_CLIENT_ID` | *(empty)* | Auth0 SPA client id |
| `VITE_AUTH0_AUDIENCE` | `https://api.shopnexus.app` | Must equal `AUTH0_AUDIENCE` |
| `VITE_API_BASE_URL` | *(empty, same origin)* | Set only when the API is on another origin (then add that origin to `CORS_ALLOWED_ORIGINS`) |
| `API_PROXY_TARGET` | `http://localhost:8081` | Dev-server proxy target for `/api` |

### Docker Compose only

| Variable | Default | Purpose |
|---|---|---|
| `POSTGRES_DB` / `POSTGRES_USER` / `POSTGRES_PASSWORD` | `shopnexus` | Creates the database container |
| `UI_HOST_PORT` / `API_HOST_PORT` / `SINGLE_HOST_PORT` | `8088` / `8081` / `8090` | Published ports |
| `POSTGRES_HOST_PORT` | `5433` | Postgres on the host (5433 to avoid clashing with a local Postgres) |
| `PROMETHEUS_HOST_PORT` / `GRAFANA_HOST_PORT` | `9090` / `3001` | Monitoring UIs |
| `APP_PUBLIC_URL_DOCKER`, `PAYNEXUS_BASE_URL_DOCKER`, `PAYNEXUS_CALLBACK_URL_DOCKER` | `:8088` URLs | The same settings as seen from the multi-image stack |
| `APP_PUBLIC_URL_SINGLE`, `PAYNEXUS_CALLBACK_URL_SINGLE` | `:8090` URLs | The same settings for the single-app container |
| `IMAGE_TAG` | `local` | Tag for the built images |

## 4. Auth0 setup (about 10 minutes)

1. **Create the API.** Applications → APIs → *Create API*: name `ShopNexus API`, identifier `https://api.shopnexus.app`
   (this becomes `AUTH0_AUDIENCE`), signing algorithm RS256.
2. **Create the SPA.** Applications → *Create Application* → Single Page Web Application, `ShopNexus Web`:
   - Allowed Callback URLs, Logout URLs and Web Origins:
     `http://localhost:5173, http://localhost:8088, http://localhost:8090` (plus your deployed URL)
   - Advanced → Grant Types: Authorization Code and Refresh Token. Turn on *Refresh Token Rotation*.
   - Connections: enable `google-oauth2` and/or Username-Password.
3. **Add profile and role claims to the access token.** Actions → Library → *Create Action* (trigger: Login / Post Login),
   then deploy it and add it to the Login flow:
   ```js
   exports.onExecutePostLogin = async (event, api) => {
     const ns = 'https://shopnexus.app/';            // = AUTH0_CLAIM_NAMESPACE
     api.accessToken.setCustomClaim(ns + 'email', event.user.email);
     api.accessToken.setCustomClaim(ns + 'email_verified', event.user.email_verified);
     api.accessToken.setCustomClaim(ns + 'name', event.user.name);
     api.accessToken.setCustomClaim(ns + 'picture', event.user.picture);
     api.accessToken.setCustomClaim(ns + 'roles', event.authorization?.roles ?? []);
   };
   ```
4. **Admins.** User Management → Roles → create `ADMIN` and assign it, or list the e-mails in `ADMIN_EMAILS`.
   Roles can also be changed later in the ShopNexus admin console (Users tab).
5. Put the values into `.env`: `AUTH0_ISSUER_URI`, `AUTH0_AUDIENCE`, `VITE_AUTH0_DOMAIN`, `VITE_AUTH0_CLIENT_ID`, and
   **remove `local-auth`** from `SPRING_PROFILES_ACTIVE`. Rebuild the UI image, because `VITE_*` values are compiled into it.

On first sign-in the API creates the local user (identity schema) from the token claims. The UI then syncs the ID-token
profile (`PUT /api/me`), and a welcome e-mail is sent.

## 5. PayNexus setup (live mode)

ShopNexus integrates the PayNexus **Payment Gateway API** (`Payment-System-PayNexus/docs/api/PAYMENT_GATEWAY_API.md`):

1. Start PayNexus (API on `:8080`, UI on `:3000`), register, verify your e-mail, and go to **Dashboard → Developer / API**.
2. Apply as a merchant:
   - **Callback URL:** `http://localhost:5173/checkout/return` (dev server), `http://localhost:8088/checkout/return`
     (Docker UI) or `http://localhost:8090/checkout/return` (single image). The `PAYNEXUS_CALLBACK_URL*` you use
     must be on the same host.
   - **Webhook URL:** `http://host.docker.internal:8081/api/payments/webhooks/paynexus` if PayNexus runs in Docker, or
     `http://localhost:8081/api/payments/webhooks/paynexus` if it doesn't.
3. After admin approval, click **Generate API keys** and copy them into `PAYNEXUS_API_KEY`, `PAYNEXUS_API_SECRET` and
   `PAYNEXUS_WEBHOOK_SECRET`. Then set `PAYNEXUS_MODE=live`.
4. Test: amounts whose rupee part ends in **01** (e.g. ₹1001) are declined by the PayNexus issuer simulator.

Flow: checkout → `POST /gateway/v1/checkout/sessions` → shopper pays on PayNexus `checkoutUrl` → redirect to
`/checkout/return?...&paynexus_signature=…` → API verifies `HMAC(session|payment|order|status)` and re-reads the session
and payment server-to-server → order confirmed. The `payment.success` / `payment.failed` webhooks (`X-PayNexus-Signature: t=…,v1=…`)
drive the same idempotent path. Cancelling a paid order calls `POST /payments/{id}/refunds`.

## 6. Brevo setup

1. Create a free Brevo account, then go to **SMTP & API → API Keys → Generate a new API key** and copy it to `BREVO_API_KEY`.
2. **Senders, Domains & Dedicated IPs → Senders → Add a sender** and verify it, then set `BREVO_SENDER_EMAIL`.
3. Restart the API. The startup log says `E-mail delivery via Brevo as …`. Every delivery is recorded in the
   `notification.notifications` table and shown in the admin console (Notifications tab), together with the Brevo message id or error.

## 7. Production checklist

- Never use `local-auth` in production (it lets anyone mint tokens).
- Use strong `POSTGRES_PASSWORD` / `DB_PASSWORD`, managed Postgres with backups, and TLS (`?sslmode=require`).
- Use `rediss://` with a password for managed Redis.
- Set `APP_PUBLIC_URL` and `CORS_ALLOWED_ORIGINS` to your real domain.
- Keep `/actuator/prometheus` (and port 8081) private, reachable only from Prometheus or your network. The public
  UI (nginx) proxies only `/api`.
- Rotate PayNexus and Brevo keys if they ever leak. They're read only from the environment.
