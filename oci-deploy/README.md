# Deploy ShopNexus to an OCI VM (no Docker)

How to run ShopNexus on a small Oracle Cloud VM, such as the **AMD VM.Standard.E2.1.Micro** (1 OCPU, 1 GB RAM).
It can share that VM with PayNexus. Docker uses too much memory on a machine this small, so the build and
the run happen in different places:

| Where | What runs |
|---|---|
| **Your laptop** | Builds the React/Vite UI, copies it into Spring Boot's `static/`, and packages **one jar** (storefront, admin console and `/api`) |
| **The VM** | Java 25 JRE + the services ShopNexus needs + a systemd service on **port 8081** |

| File | Runs on | Purpose |
|---|---|---|
| `build-jar.sh` | laptop | `vite build` → copy into `shopnexus-api/src/main/resources/static` → `mvnw package` → `dist/shopnexus-api.jar` |
| `deploy.sh` | laptop | Uploads the jar and control scripts, restarts, waits for health. `--setup` runs `setup-vm.sh` first. `--rollback` restores the previous jar |
| `setup-vm.sh` | VM (root) | One-time setup: swap, runs `env-setup.sh`, database and user, secrets, systemd unit `shopnexus`, firewall. Safe to run again |
| `env-setup.sh` | VM (root) | Installs only the dependencies: Java, PostgreSQL, Redis, and optionally Elasticsearch and Prometheus + Grafana, each with a memory cap |
| `start-shopnexus.sh` / `stop-shopnexus.sh` / `restart-shopnexus.sh` | VM | Control the app. Copied to `/techravi-apps/` on every deploy |

### Folder layout on the VM (shared with PayNexus)

```
/techravi-apps/
├── shopnexus-api.jar         ← latest ShopNexus build        (PayNexus: paynexus-api.jar)
├── shopnexus-api.jar.prev    ← previous build (rollback)
├── start-shopnexus.sh  stop-shopnexus.sh  restart-shopnexus.sh
└── env/
    └── shopnexus.env         ← settings + secrets (created on the VM, mode 600, never in git)
```

Create the folders once as root with `sudo mkdir -p /techravi-apps/env`. The scripts never create the folders or change them; they only copy files in.
When root owns `/techravi-apps`, the app runs as a dedicated `shopnexus` system user, never as root.

---

## 1. What ShopNexus needs, and does it fit in 1 GB?

| Dependency | Needed? | RAM on the VM | Free hosted alternative (nothing installed on the VM) |
|---|---|---|---|
| Java 25 JRE + the app | yes | ~450–500 MB | — |
| **PostgreSQL** | yes | ~80–120 MB (shared with PayNexus) | Neon, Supabase, Aiven free tiers |
| **Redis** (carts + cache) | **yes** | ~10–60 MB (capped at 48 MB) | Upstash, Redis Cloud free tiers |
| Elasticsearch 9 | **no**, only if `SEARCH_ENGINE=elasticsearch`. The built-in PostgreSQL search works without it | **~800 MB–1 GB** | Elastic Cloud (trial), Bonsai (sandbox) |
| Prometheus + Grafana | no (metrics dashboards) | ~250–350 MB | Grafana Cloud free tier |

**On the 1 GB VM:** Java + PostgreSQL + Redis fit, with the 2 GB swap that setup adds. **Elasticsearch doesn't fit**: its heap alone
is 512 MB, so `env-setup.sh` refuses it below 3 GB RAM unless you pass `--force`. Running PayNexus and ShopNexus together on one 1 GB VM
works but swaps a lot and is slow. Two options:

- **Option A (still free, everything on OCI):** create an **Ampere A1** VM (Always Free allows up to 4 OCPU / 24 GB in total). Everything fits
  there, including Elasticsearch and monitoring: use `--all`. The scripts support ARM automatically.
- **Option B (1 GB VM + free hosted services):** keep only the app on OCI and use free hosted PostgreSQL, Redis or Elasticsearch
  (the `--no-postgres`, `--no-redis` and `--external-elasticsearch` options below). Pick a hosted region close to your OCI region
  (for example Mumbai or Hyderabad), because every request travels to it. Check each provider's current free-tier limits.

## 2. In the OCI console (one time)

1. **Instance**: Ubuntu 24.04. Shape E2.1.Micro (AMD) or Ampere A1. Public subnet with a public IPv4 address. Add your SSH key.
2. **Open port 8081**: VCN → Subnet → **Security List** → *Add Ingress Rule*: source `0.0.0.0/0`, TCP, destination port `8081`.
   (8080 is for PayNexus if it runs on the same VM; 3000 for Grafana only if you want it public. An SSH tunnel is safer, see §6.)
   Don't open 5432, 6379, 9200 or 9090: those services listen on localhost only.
3. On the VM, as root: `mkdir -p /techravi-apps/env`

## 3. First deployment

```bash
./oci-deploy/build-jar.sh
```
Then choose **one** of these setups:
```bash
# Everything on the VM except Elasticsearch (fits 1 GB):  Java + PostgreSQL + Redis
./oci-deploy/deploy.sh ubuntu@<VM_IP> -i ~/.ssh/<key> --setup

# Bigger VM (Ampere A1): everything, including Elasticsearch, Prometheus and Grafana
./oci-deploy/deploy.sh ubuntu@<VM_IP> -i ~/.ssh/<key> --setup --all

# 1 GB VM + free hosted services: only Java on the VM
./oci-deploy/deploy.sh ubuntu@<VM_IP> -i ~/.ssh/<key> --setup --no-postgres --no-redis --external-elasticsearch
```
Use `ubuntu@` (or `opc@`), not `root@`, because OCI blocks root SSH login. `deploy.sh` uses `sudo` on the VM.

**When you use hosted services:** setup writes `<placeholders>` into `/techravi-apps/env/shopnexus.env`. Fill them in, then run
`/techravi-apps/start-shopnexus.sh` (or `deploy.sh` again):

| Setting | Example format |
|---|---|
| `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` | `jdbc:postgresql://<host>:5432/<db>?sslmode=require` (Neon/Supabase show these values in their dashboards) |
| `REDIS_URL` | `rediss://default:<password>@<host>:6379` (note `rediss` = TLS; Upstash shows this URL) |
| `ELASTICSEARCH_URL` / `_USERNAME` / `_PASSWORD` | `https://<deployment>.es.<region>.cloud.es.io:443` plus your user and password |

Open **`http://<VM_IP>:8081`**. The first start runs the Flyway migrations and takes 1–3 minutes on 1 OCPU.

## 4. Login: read this before sharing the URL

Setup starts in **`local-auth`** mode, so you can log in without any Auth0 setup. That's fine for a private demo.
**But anyone who can reach the site can get an ADMIN token** (`POST /api/dev/token` with `"admin": true`).
Before you share the URL publicly, switch to Auth0:
1. Rebuild with the public Auth0 values:
   `VITE_AUTH0_DOMAIN=<tenant>.auth0.com VITE_AUTH0_CLIENT_ID=<id> ./oci-deploy/build-jar.sh`
2. In `shopnexus.env`, set `SPRING_PROFILES_ACTIVE=prod`, `AUTH0_ISSUER_URI`, `AUTH0_AUDIENCE` and `ADMIN_EMAILS`.
3. In Auth0, add `http://<VM_IP>:8081` (or your domain) to the allowed callback, logout and web-origin URLs.
4. Run `./oci-deploy/deploy.sh ubuntu@<VM_IP>`.

## 5. Settings in `/techravi-apps/env/shopnexus.env`

Edit it with `sudo nano /techravi-apps/env/shopnexus.env`, then run `/techravi-apps/restart-shopnexus.sh`.

| Setting | Default | Change it when |
|---|---|---|
| `APP_PUBLIC_URL`, `CORS_ALLOWED_ORIGINS`, `PAYNEXUS_CALLBACK_URL` | `http://<VM_IP>:8081…` | You add a domain or HTTPS |
| `PAYNEXUS_MODE` | `simulator` (built-in sandbox) | You want real PayNexus payments: `live` plus `PAYNEXUS_BASE_URL`, `PAYNEXUS_API_KEY`, `PAYNEXUS_API_SECRET` and `PAYNEXUS_WEBHOOK_SECRET` from the PayNexus merchant console. On the same VM: `PAYNEXUS_BASE_URL=http://127.0.0.1:8080/gateway/v1`. Register `http://<VM_IP>:8081/checkout/return` as the callback in PayNexus |
| `BREVO_API_KEY`, `BREVO_SENDER_EMAIL` | empty (emails only logged and shown in admin Notifications) | You want real email |
| `SEARCH_ENGINE` | `postgres` (`elasticsearch` with `--all`, `--with-elasticsearch` or `--external-elasticsearch`) | — |
| `JAVA_OPTS` | `-Xmx320m …` | Bigger VM: for example `-Xmx1g` on Ampere A1 |
| `DB_POOL_SIZE` | `5` | — (keeps PostgreSQL connections low when shared with PayNexus) |

## 6. Everyday use

```bash
# On your laptop
./oci-deploy/build-jar.sh && ./oci-deploy/deploy.sh ubuntu@<VM_IP> -i ~/.ssh/<key>   # new version
./oci-deploy/deploy.sh ubuntu@<VM_IP> -i ~/.ssh/<key> --rollback                     # previous jar

# On the VM
/techravi-apps/start-shopnexus.sh
/techravi-apps/stop-shopnexus.sh
/techravi-apps/restart-shopnexus.sh
sudo journalctl -u shopnexus -f                  # logs
free -m                                          # memory and swap
redis-cli info memory | grep used_memory_human   # Redis usage

# Grafana (if installed with --with-monitoring/--all) through an SSH tunnel, without opening port 3000:
ssh -i ~/.ssh/<key> -L 3000:127.0.0.1:3000 ubuntu@<VM_IP>    # then open http://localhost:3000 (password printed by setup)

# Database backup
sudo -u postgres pg_dump -Fc shopnexus > ~/shopnexus-$(date +%F).dump
```

## 7. Troubleshooting

| Symptom | Fix |
|---|---|
| Browser times out on `:8081` | Check the Security List rule, and `sudo iptables -L INPUT -n --line-numbers` (8081 ACCEPT must come before REJECT) |
| `RedisConnectionFailure` in the logs | Check `systemctl status redis-server`, or with hosted Redis: `REDIS_URL` must use `rediss://` and the correct password |
| `Connection refused … 9200` | `SEARCH_ENGINE=elasticsearch` but Elasticsearch isn't running. Set `SEARCH_ENGINE=postgres` or start/install Elasticsearch |
| OOM or restart loops | Check `free -m`. Stop Elasticsearch and monitoring (`sudo systemctl disable --now elasticsearch grafana-server prometheus`), or lower `-Xmx` |
| `env-setup.sh` refuses Elasticsearch | Less than 3 GB RAM. Use Ampere A1 or a hosted Elasticsearch, or pass `--force` (expect heavy swapping) |
| Hosted PostgreSQL: SSL error | Add `?sslmode=require` to `DB_URL` |
