# ShopNexus: e-commerce modular monolith

A Flipkart-style store: catalog and search, cart, checkout with **PayNexus** or cash on delivery, orders with tracking and
cancellation, **PDF invoices**, transactional **e-mails (Brevo)**, **Auth0** login and a full **admin console**.

- **Backend:** Spring Boot 4.2 + **Spring Modulith 2.2** (Java 25). One deployable, strict module boundaries, event-driven.
- **Frontend:** React 18 + Vite + Tailwind (`shopnexus-ui`).
- **Data:** **one PostgreSQL database** with a schema per module (normalized, Flyway), **Redis** caching, optional **Elasticsearch** search.
- **Ops:** multi-image Docker Compose or a **single-application image**, Prometheus + **Grafana** dashboard.

---

## Contents

1. [Architecture](#1-architecture)
2. [Modules](#2-modules)
3. [Data model](#3-data-model)
4. [Key flows](#4-key-flows)
5. [Run it](#5-run-it): [Docker multi-image](#51-docker-multi-image-recommended) · [single image](#52-docker-single-application-image) · [local dev](#53-local-development)
6. [Configuration and environment variables](#6-configuration-and-environment-variables)
7. [API overview](#7-api-overview)
8. [Caching](#8-caching)
9. [Observability](#9-observability)
10. [Testing](#10-testing)
11. [Project layout](#11-project-layout)
12. [Deploying on free tiers](#12-deploying-on-free-tiers)

---

## 1. Architecture

```mermaid
flowchart LR
    subgraph Browser
        SPA["React SPA<br/>storefront + admin console"]
    end
    subgraph Edge["shopnexus-ui (nginx)"]
        NGINX["static files<br/>/api → reverse proxy"]
    end
    subgraph API["shopnexus-api (Spring Boot, Spring Modulith)"]
        direction TB
        IDN[identity] --- CAT[catalog] --- INV[inventory]
        CRT[cart] --- ORD[order] --- PAY[payment]
        BIL[invoice] --- NOT[notification] --- ADM[admin]
        OUTBOX[("event publication<br/>registry (outbox)")]
    end
    PG[("PostgreSQL<br/>1 DB · schema per module")]
    RD[("Redis<br/>cache")]
    ES[("Elasticsearch<br/>optional search")]
    AUTH0["Auth0"]
    PNX["PayNexus<br/>Gateway API"]
    BREVO["Brevo<br/>e-mail API"]
    PROM["Prometheus"] --> GRAF["Grafana"]

    SPA -- "login (OIDC)" --> AUTH0
    SPA -- "/api + Bearer JWT" --> NGINX --> API
    API --> PG & RD & ES
    PAY -- "sessions, refunds" --> PNX
    PNX -- "signed webhooks / redirects" --> PAY
    NOT -- "transactional mail + PDF" --> BREVO
    PROM -- "/actuator/prometheus" --> API
```

**Design principles**

| Principle | How it is applied |
|---|---|
| Modular monolith | Every top-level package under `com.shopnexus` is an application module. Other modules may use only its **base package** (API interface + events). Sub-packages (`internal`, `web`, …) are private. `ModularityTests` fails the build on violations or cycles. |
| One database, owned schemas | One PostgreSQL database. Each module owns exactly one schema (`identity`, `catalog`, `inventory`, `cart`, `ordering`, `payment`, `billing`, `notification`). Foreign keys exist **inside** a module. Across modules there are only id references, so a module can be extracted later. |
| Events between modules | Side effects (confirm order, issue invoice, send e-mail, reindex search) use `@ApplicationModuleListener`: async, after commit, in their own transaction, persisted in the **JDBC event-publication registry** (transactional outbox) and retried until they succeed. Every listener is idempotent. |
| Schema as code | Flyway migrations (`V1`–`V11`). Hibernate runs with `ddl-auto=validate`. Never edit an applied migration; add a new one. |
| Security | Stateless OAuth2 resource server. Auth0 JWTs are validated for issuer and audience. Users are provisioned just in time. Roles come from the DB plus Auth0 claims. Method security guards `/api/admin/**`. |
| Correctness | Server-side pricing. Atomic conditional stock updates (no overselling). An order state machine. Optimistic locking (`@Version`). Payment results re-verified with the gateway. Signed webhooks and callbacks. |
| Errors | RFC 9457 `ProblemDetail` everywhere (`type`, `title`, `detail`, `code`, `errors`). |
| Config | 12-factor. Every environment-specific value is an env var (see [section 6](#6-configuration-and-environment-variables)). Secrets live only in a git-ignored `.env`. |

## 2. Modules

| Module (package) | Responsibility | Public API (base package) | Publishes / listens |
|---|---|---|---|
| `shared` (open) | Errors → ProblemDetail, typed Redis cache config, principal type, CORS/OpenAPI, SPA fallback, outbox retry job | `AuthenticatedUser`, `CacheSpec`, `PageResponse` | n/a |
| `identity` | Users (just-in-time from Auth0), roles, addresses, **HTTP security**, dev login | `IdentityApi`, `UserSummary` | publishes `UserRegistered` |
| `catalog` | Categories, brands, products, images, highlights, reviews, search (Postgres / Elasticsearch) | `CatalogApi`, `ProductSnapshot` | publishes `ProductChanged` (search index sync) |
| `inventory` | On-hand stock, reservations (reserve → commit / release / restock), low-stock alerts | `InventoryApi` | n/a |
| `cart` | Server-side cart per user, guest-cart merge on login | `CartApi` | n/a |
| `order` | Checkout saga, pricing, order state machine, cancellation, expiry of unpaid orders | `OrderApi`, `OrderStatus` | listens `PaymentCompleted`/`PaymentFailed`; publishes `OrderConfirmed`, `OrderStatusChanged` |
| `payment` | PayNexus (live adapter + in-process simulator), COD, signed callback and webhook, refunds, audit trail | `PaymentApi`, `PaymentMethod` | publishes `PaymentCompleted`, `PaymentFailed` |
| `invoice` | Invoice per paid order (no tax lines), **PDF** rendering (Thymeleaf → openhtmltopdf), voiding on cancellation | `InvoiceApi` | listens `OrderConfirmed`, `OrderStatusChanged`; publishes `InvoiceIssued` |
| `notification` | Brevo e-mail gateway, Thymeleaf **e-mail templates**, idempotent delivery log | `NotificationApi` | listens to `UserRegistered`, `OrderConfirmed`, `InvoiceIssued` (PDF attached), `OrderStatusChanged`, `PaymentFailed` |
| `admin` | Cross-module dashboard (revenue, orders by status, users, low stock, failed e-mails) | n/a | n/a |

Allowed dependency direction (acyclic, verified by `ModularityTests`):

```mermaid
flowchart TD
    admin --> order & catalog & identity & inventory & invoice & notification
    notification --> identity & order & payment & invoice
    invoice --> order
    order --> cart & catalog & inventory & payment & identity
    cart --> catalog & inventory
    catalog --> inventory
```

Running `ModularityTests` also writes PlantUML component diagrams and module canvases to
`shopnexus-api/target/spring-modulith-docs/`.

## 3. Data model

One database, `shopnexus`. Schemas and tables (3NF; snapshots are deliberate where history must not change):

| Schema | Tables | Notes |
|---|---|---|
| `identity` | `users`, `addresses` | `users.auth_subject` = Auth0 `sub` (unique). At most one default address per user (partial unique index). |
| `catalog` | `categories`, `brands`, `products`, `product_images`, `product_highlights`, `reviews` | `products.rating_avg/rating_count` are documented denormalized aggregates for read speed. One review per user per product. |
| `inventory` | `inventory_items`, `stock_reservations` | `CHECK (reserved <= on_hand)`. Reservation status `RESERVED → COMMITTED / RELEASED / RETURNED`. |
| `cart` | `carts`, `cart_items` | Unique (cart, product). Quantity 1–10. |
| `ordering` | `orders`, `order_items`, `order_status_history` | Shipping address and item title/price are **snapshots** at purchase time. Full status audit trail. |
| `payment` | `payments`, `payment_events` | `gateway_ref` = PayNexus session (`cks_…`), `gateway_payment_id` = payment (`pay_…`). Append-only event log. |
| `billing` | `invoices`, `invoice_lines`, `invoice_documents` | Sequential numbers `INV-YYYY-000001`. PDF stored separately (`bytea`) so listings never load binaries. |
| `notification` | `notifications` | Unique (template, reference, recipient) for idempotent delivery. |
| `public` | `event_publication`, `flyway_schema_history` | Modulith outbox and migration history. |

Seed data (`V9__seed_demo_catalog.sql`) loads the 33 demo products, 8 categories, reviews and stock that the UI previously
served from a hard-coded file.

## 4. Key flows

**Checkout (PayNexus)**

```mermaid
sequenceDiagram
    participant UI
    participant Order
    participant Inventory
    participant Payment
    participant PayNexus
    UI->>Order: POST /api/orders {address, PAYNEXUS}
    Order->>Order: price server-side cart (TX1)
    Order->>Inventory: reserve stock atomically (TX1)
    Order->>Payment: initiate
    Payment->>PayNexus: POST /checkout/sessions
    Payment-->>UI: checkoutUrl (or sandbox sheet in simulator mode)
    UI->>PayNexus: shopper pays on hosted page
    PayNexus-->>UI: redirect /checkout/return?…&paynexus_signature
    UI->>Payment: POST /api/payments/paynexus/callback
    Payment->>Payment: verify HMAC, re-read session + payment
    Payment-)Order: PaymentCompleted (outbox)
    Order->>Inventory: commit stock
    Order-)Invoice: OrderConfirmed
    Invoice-)Notification: InvoiceIssued → e-mail with PDF
```

- **COD:** the payment is accepted immediately (`PENDING_COLLECTION`), and the same `PaymentCompleted` path confirms the order.
- **Unpaid orders** are cancelled after `PAYMENT_WINDOW` (30 min) and their stock is released.
- **Cancellation:** customers can cancel until the order ships. Admins can cancel or move status (`CONFIRMED → PACKED → SHIPPED → DELIVERED`). Cancelling restocks inventory, refunds via PayNexus (or voids COD), marks the invoice **VOID** (the PDF is re-rendered with a watermark) and sends an e-mail.

## 5. Run it

Prerequisites: Docker Desktop. For local development you also need **JDK 25**, **Node 20+**, and Maven (or `./mvnw`).

```bash
git clone <repo> && cd shopnexus-ecommerce
cp .env.example .env          # works as-is for a local demo; see docs/CONFIGURATION.md for real credentials
```

Demo logins (`local-auth` profile, the default in Docker): **Demo User**, **Aarav Kapoor**, or **Store Admin**
(`admin@shopnexus.app`, opens `/admin`). Any other e-mail also works.

### 5.1 Docker: multi-image (recommended)

```bash
docker compose up -d --build                       # postgres, redis, api, ui, prometheus, grafana
docker compose --profile search up -d --build      # + elasticsearch (also set SEARCH_ENGINE=elasticsearch in .env)
docker compose ps                                  # wait until api is "healthy" (~1–2 min on first boot)
```

| URL | What |
|---|---|
| http://localhost:8088 | Storefront + admin console (nginx image, proxies `/api`) |
| http://localhost:8081/swagger-ui.html | API docs (Swagger UI) |
| http://localhost:8081/actuator/health | Health |
| http://localhost:3001 | Grafana (`admin` / `admin`) → **ShopNexus · Overview** |
| http://localhost:9090 | Prometheus |
| localhost:5433 | PostgreSQL (`shopnexus` / `shopnexus`) |

Stop: `docker compose down` (keeps data) · `docker compose down -v` (also deletes the database, Grafana and Prometheus volumes).

### 5.2 Docker: single-application image

The root `Dockerfile` builds the UI, copies `dist/` into the backend's `classpath:/static`, and produces **one** Spring
Boot jar that serves the storefront, admin console and `/api` (SPA deep links fall back to `index.html`).
`shopnexus-api/Dockerfile` (API only) and `shopnexus-ui/Dockerfile` (nginx) stay available for the multi-image setup.

```bash
# with the compose infrastructure
docker compose --profile single up -d --build postgres redis app      # → http://localhost:8090

# or standalone
docker build -t shopnexus-app .
docker run -p 8081:8081 --env-file .env \
  -e DB_URL=jdbc:postgresql://host.docker.internal:5433/shopnexus -e REDIS_URL=redis://host.docker.internal:6379 \
  shopnexus-app
```

### 5.3 Local development

```bash
# 1. infrastructure (Postgres :5432, Redis :6379; add --profile search for Elasticsearch :9200)
docker compose -f shopnexus-api/compose.yaml up -d

# 2. API on :8081 with the dev login (reads ../.env automatically)
cd shopnexus-api
./mvnw spring-boot:run -Dspring-boot.run.profiles=local-auth
#    IDE: run ShopnexusApiApplication with JDK 25, env SPRING_PROFILES_ACTIVE=local-auth
#    No Docker running? `./mvnw spring-boot:test-run` starts the API on Testcontainers instead.

# 3. UI on :5173 (proxies /api → :8081)
cd ../shopnexus-ui
npm install
npm run dev                  # http://localhost:5173
```

Useful commands:

| Command | Where | What |
|---|---|---|
| `./mvnw test` | `shopnexus-api` | Unit, modularity and Testcontainers integration tests (needs Docker) |
| `./mvnw package` | `shopnexus-api` | Executable jar in `target/` |
| `npm run typecheck && npm run lint && npm run build` | `shopnexus-ui` | Type check, lint, production build |

> **IDE note:** if your IDE built the project when the pom still said Java 27, refresh the Maven project
> (Maven → Update Project) so it compiles with **Java 25**. Otherwise you'll see `Unsupported class file version 71`.

## 6. Configuration and environment variables

All settings come from environment variables. Locally they come from the **git-ignored `.env`**, created from
`.env.example`. **[docs/CONFIGURATION.md](docs/CONFIGURATION.md)** has the complete reference: which file each value
goes in, where to obtain every credential, and step-by-step Auth0, PayNexus and Brevo setup.

| Group | Variables | Default / notes |
|---|---|---|
| Login mode | `SPRING_PROFILES_ACTIVE`, `DEV_JWT_SECRET`, `ADMIN_EMAILS` | `local-auth` = built-in dev login (Docker default). Remove it to use Auth0. |
| Auth0 (API) | `AUTH0_ISSUER_URI`, `AUTH0_AUDIENCE`, `AUTH0_CLAIM_NAMESPACE` | issuer + audience are validated on every token |
| Auth0 (UI, public) | `VITE_AUTH0_DOMAIN`, `VITE_AUTH0_CLIENT_ID`, `VITE_AUTH0_AUDIENCE` | Empty domain = dev login screen. Baked into the UI at build time. |
| Database | `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `DB_POOL_SIZE`; Docker: `POSTGRES_DB/USER/PASSWORD` | `jdbc:postgresql://localhost:5432/shopnexus` |
| Cache | `REDIS_URL` | `redis://localhost:6379` |
| Search | `SEARCH_ENGINE`, `ELASTICSEARCH_URL/USERNAME/PASSWORD`, `ELASTICSEARCH_HEALTH_ENABLED` | `postgres` (or `elasticsearch`) |
| Payments | `PAYNEXUS_MODE`, `PAYNEXUS_BASE_URL`, `PAYNEXUS_API_KEY`, `PAYNEXUS_API_SECRET`, `PAYNEXUS_WEBHOOK_SECRET`, `PAYNEXUS_CALLBACK_URL`, `PAYMENT_WINDOW` | `simulator`, no PayNexus needed |
| E-mail | `BREVO_API_KEY`, `BREVO_SENDER_EMAIL`, `BREVO_SENDER_NAME` | Empty key = e-mails are logged only |
| URLs | `APP_PUBLIC_URL`, `CORS_ALLOWED_ORIGINS`, `PORT` | `http://localhost:5173`, API port `8081` |
| Invoice | `INVOICE_SELLER_NAME`, `INVOICE_SELLER_ADDRESS`, `INVOICE_SELLER_EMAIL` | Printed on PDFs |
| Docker ports | `UI_HOST_PORT` 8088, `API_HOST_PORT` 8081, `SINGLE_HOST_PORT` 8090, `POSTGRES_HOST_PORT` 5433, `PROMETHEUS_HOST_PORT` 9090, `GRAFANA_HOST_PORT` 3001 | n/a |
| Grafana | `GRAFANA_ADMIN_USER`, `GRAFANA_ADMIN_PASSWORD` | `admin` / `admin` |
| Docker URL overrides | `APP_PUBLIC_URL_DOCKER`, `PAYNEXUS_BASE_URL_DOCKER`, `PAYNEXUS_CALLBACK_URL_DOCKER`, `APP_PUBLIC_URL_SINGLE`, `PAYNEXUS_CALLBACK_URL_SINGLE` | URLs as seen from the containers |

## 7. API overview

Full contract: Swagger UI at `/swagger-ui.html` (OpenAPI JSON at `/v3/api-docs`). Errors are `application/problem+json`.

| Area | Endpoints | Auth |
|---|---|---|
| Catalog | `GET /api/categories` · `GET /api/products?q&category&sort&minPrice&maxPrice&minRating&page&size` · `GET /api/products/{id}` · `GET/POST /api/products/{id}/reviews` | public (posting reviews needs a user) |
| Me | `GET/PUT /api/me` · `GET/POST/PUT/DELETE /api/me/addresses[/{id}]` | user |
| Cart | `GET/DELETE /api/cart` · `POST /api/cart/items` · `PUT/DELETE /api/cart/items/{productId}` · `POST /api/cart/merge` | user |
| Orders | `POST /api/orders` (checkout) · `GET /api/orders` · `GET /api/orders/{orderNumber}` · `POST /api/orders/{orderNumber}/cancel` | user |
| Payments | `POST /api/payments/{id}/confirm` (simulator) · `POST /api/payments/paynexus/callback` · `GET /api/payments/{id}` · `POST /api/payments/webhooks/paynexus` (HMAC-signed) | user / signature |
| Invoices | `GET /api/invoices/by-order/{orderNumber}` · `GET …/pdf` | user (owner) |
| Admin | `GET /api/admin/dashboard` · `/api/admin/orders` (+ `PATCH …/{n}/status`) · `/api/admin/products` (CRUD, activate/deactivate) · `/api/admin/inventory` · `/api/admin/users` (+ role) · `/api/admin/payments` · `/api/admin/invoices` (+ PDF) · `/api/admin/notifications` | ADMIN |
| Dev only | `POST /api/dev/token {email, name, admin}` | `local-auth` profile only |

## 8. Caching

Redis via Spring Cache. Each cache is declared with a `CacheSpec` (name, TTL, exact JSON type), stored as readable
JSON under `shopnexus::<cache>::<key>`, with hit/miss statistics exported to Prometheus. If Redis is down, requests
fall back to the database (`CacheErrorHandler`) instead of failing.

| Cache | TTL | Evicted when |
|---|---|---|
| `catalog.categories` | 6 h | n/a (static reference data) |
| `catalog.product` | 30 min | product updated, activated or deactivated, new review |
| `catalog.search` | 5 min | any product change or new review |
| `catalog.reviews` | 10 min | new review |
| `cart.byUser` | 1 h | refreshed on every cart write (`@CachePut`), evicted on clear |
| `identity.principal` | 15 min | profile or role change. Avoids a DB hit on every authenticated request. |

Stock is **never cached**. It is added to cached product data with a single batched query, so availability is always current.
Browser and CDN caching: `Cache-Control` on categories, immutable hashed assets in nginx.

## 9. Observability

- `/actuator/health` (liveness and readiness probes), `/actuator/info`, `/actuator/metrics`, `/actuator/modulith` (module graph), and
  **`/actuator/prometheus`**.
- Metrics: HTTP rate, errors and latency histograms (p95/p99), JVM, Hikari pool, Redis cache hit ratio, plus business metrics
  `shopnexus_orders_total{event=placed|confirmed|cancelled|payment_failed, payment_method}` and `shopnexus_revenue_total`.
- **Prometheus** (`monitoring/prometheus.yml`) scrapes `api:8081` and `app:8081`. **Grafana** is provisioned with the
  Prometheus datasource and the **ShopNexus · Overview** dashboard (`monitoring/grafana/`).
- Admin console → **Notifications** tab shows every e-mail attempt. **Payments** shows gateway references and failures.

## 10. Testing

`./mvnw test` (Docker required for Testcontainers):

| Test | Covers |
|---|---|
| `ModularityTests` | Module boundaries and acyclicity. Generates architecture docs. |
| `PricingPolicyTest`, `OrderStateMachineTest`, `ProductRatingTest`, `WebhookSignatureVerifierTest` | Pricing and free delivery, allowed status transitions, rating aggregation, webhook and callback HMAC (tamper and replay) |
| `CheckoutFlowIntegrationTest` (Postgres + Redis containers) | browse → cart → checkout → PayNexus confirm → order confirmed → cart emptied → invoice PDF → admin dashboard → customer cancel (restock + invoice VOID). Admin authorization (403). Overselling rejected (409). |

## 11. Project layout

```
shopnexus-ecommerce/
├── Dockerfile                    # single-application image (UI bundled into the API jar)
├── docker-compose.yml            # full stack: postgres, redis, api, ui, prometheus, grafana (+ search, single profiles)
├── .env.example                  # all environment variables → copy to .env
├── docs/CONFIGURATION.md         # credentials, setup guides, variable reference
├── monitoring/                   # prometheus.yml, Grafana provisioning + dashboard JSON
├── shopnexus-api/                # Spring Boot + Spring Modulith
│   ├── Dockerfile                # API-only image
│   ├── compose.yaml              # dev infrastructure (postgres, redis, elasticsearch)
│   └── src/main/
│       ├── java/com/shopnexus/
│       │   ├── shared/  identity/  catalog/  inventory/  cart/
│       │   └── order/  payment/  invoice/  notification/  admin/
│       └── resources/
│           ├── application.yml, application-local-auth.yml
│           ├── db/migration/     # Flyway V1–V11 (schemas, tables, seed)
│           └── templates/        # email/*.html (notification), invoice/invoice.html (PDF)
└── shopnexus-ui/                 # React + Vite + Tailwind
    ├── Dockerfile, nginx.conf.template
    └── src/{services,state,pages,components}
```

## 12. Deploying on free tiers

ShopNexus is one container (single image) or two (API + UI) plus managed backing services. Free tiers that fit a demo
(**check each provider's current limits before relying on them**):

| Need | Options |
|---|---|
| Container hosting (API or single image) | Render, Koyeb, Fly.io, Google Cloud Run, Railway (trial credit) |
| Static UI (multi-image option) | Vercel, Netlify, Cloudflare Pages (set `VITE_API_BASE_URL` + CORS) |
| PostgreSQL | Neon, Supabase, Aiven |
| Redis | Upstash, Redis Cloud |
| Search (optional) | Bonsai, Elastic Cloud trial, or keep `SEARCH_ENGINE=postgres` |
| Auth | Auth0 free plan |
| E-mail | Brevo free plan (daily sending cap) |
| Monitoring | Grafana Cloud free tier (remote-write from Prometheus or Grafana Alloy) |

Simplest path: build the root `Dockerfile` → deploy to one container host → set the env vars from
[section 6](#6-configuration-and-environment-variables) (managed Postgres/Redis URLs, Auth0, Brevo, PayNexus) → add the
deployed URL to Auth0 callback, logout and web origins, and to the PayNexus callback URL.
