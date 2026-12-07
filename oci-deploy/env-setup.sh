#!/usr/bin/env bash
# Installs the runtime dependencies ShopNexus needs on an Ubuntu VM (no Docker), each capped for a small machine:
#
#   component            default  RAM (approx.)   notes
#   Java 25 JRE          yes      (app ~450 MB)    runtime only, /opt/java/jre-25 (shared with PayNexus)
#   PostgreSQL           yes      ~80–120 MB       localhost only (shared with PayNexus if on the same VM)
#   Redis                yes      ~10–60 MB        REQUIRED: carts + cache. maxmemory 48 MB, localhost only
#   Elasticsearch 9      opt-in   ~800 MB–1 GB     only for SEARCH_ENGINE=elasticsearch (postgres search is default)
#   Prometheus + Grafana opt-in   ~250–350 MB      metrics + the provisioned ShopNexus dashboard
#
#   sudo ./env-setup.sh                                   # Java + PostgreSQL + Redis   (fits 1 GB with swap)
#   sudo ./env-setup.sh --with-elasticsearch              # + Elasticsearch            (needs >= 3 GB RAM)
#   sudo ./env-setup.sh --with-monitoring                 # + Prometheus + Grafana     (needs >= 2 GB RAM)
#   sudo ./env-setup.sh --all                             # everything                 (e.g. OCI Ampere A1)
#   --no-postgres / --no-redis   skip a component (e.g. it runs elsewhere)
#   --force                      install even if the machine has too little RAM (expect heavy swapping / OOM)
#
# Idempotent. Does not create databases, users, folders, services or secrets — setup-vm.sh does (and calls this).
set -euo pipefail

JAVA_HOME_DIR=/opt/java/jre-25
WITH_POSTGRES=true WITH_REDIS=true WITH_ES=false WITH_MON=false FORCE=false
for arg in "$@"; do
  case "$arg" in
    --no-postgres) WITH_POSTGRES=false ;;
    --no-redis) WITH_REDIS=false ;;
    --with-elasticsearch) WITH_ES=true ;;
    --with-monitoring) WITH_MON=true ;;
    --all) WITH_ES=true; WITH_MON=true ;;
    --force) FORCE=true ;;
    -h|--help) sed -n '2,19p' "$0"; exit 0 ;;
    *) echo "unknown option: $arg" >&2; exit 1 ;;
  esac
done
[[ $EUID -eq 0 ]] || { echo "run as root (sudo)" >&2; exit 1; }
SRC_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
MEM_MB=$(( $(awk '/MemTotal/{print $2}' /proc/meminfo) / 1024 ))

need_ram() {  # need_ram <component> <min MB>
  if (( MEM_MB < $2 )) && [[ "$FORCE" != true ]]; then
    echo "✗ $1 needs at least ~$2 MB RAM; this machine has ${MEM_MB} MB." >&2
    echo "  Use a bigger shape (OCI Always Free Ampere A1 gives up to 24 GB) or pass --force." >&2
    exit 1
  fi
}
[[ "$WITH_ES" == true ]] && need_ram "Elasticsearch (with app + PostgreSQL)" 3000
[[ "$WITH_MON" == true ]] && need_ram "Prometheus + Grafana (with app + PostgreSQL)" 1900

export DEBIAN_FRONTEND=noninteractive
pkgs=(curl ca-certificates gnupg)
[[ "$WITH_POSTGRES" == true ]] && pkgs+=(postgresql)
[[ "$WITH_REDIS" == true ]] && pkgs+=(redis-server)
echo "==> apt packages: ${pkgs[*]}"
apt-get update -qq
apt-get install -y -qq --no-install-recommends "${pkgs[@]}" >/dev/null

# ── Java 25 JRE ───────────────────────────────────────────────────────────────
echo "==> Java 25 JRE in $JAVA_HOME_DIR"
if [[ ! -x "$JAVA_HOME_DIR/bin/java" ]]; then
  case "$(uname -m)" in
    x86_64) arch=x64 ;;        # OCI E2.1.Micro (AMD)
    aarch64) arch=aarch64 ;;   # OCI Ampere A1
    *) echo "unsupported CPU: $(uname -m)" >&2; exit 1 ;;
  esac
  tmp="$(mktemp -d)"
  curl -fsSL -o "$tmp/jre.tar.gz" \
    "https://api.adoptium.net/v3/binary/latest/25/ga/linux/$arch/jre/hotspot/normal/eclipse"
  mkdir -p "$JAVA_HOME_DIR"
  tar xzf "$tmp/jre.tar.gz" -C "$JAVA_HOME_DIR" --strip-components=1
  rm -rf "$tmp"
fi
[[ -e /usr/local/bin/java ]] || ln -s "$JAVA_HOME_DIR/bin/java" /usr/local/bin/java
"$JAVA_HOME_DIR/bin/java" -version 2>&1 | head -1

# ── PostgreSQL ────────────────────────────────────────────────────────────────
if [[ "$WITH_POSTGRES" == true ]]; then
  echo "==> PostgreSQL low-memory tuning (localhost only)"
  PG_CONF_DIR="$(ls -d /etc/postgresql/*/main | sort -V | tail -1)"
  mkdir -p "$PG_CONF_DIR/conf.d"
  # Sorted after paynexus.conf, so on a shared VM these values win (30 connections cover both apps' pools).
  cat > "$PG_CONF_DIR/conf.d/shopnexus.conf" <<'EOF'
# ShopNexus (and PayNexus) on a small VM: keep PostgreSQL around 100 MB.
shared_buffers = 64MB
effective_cache_size = 256MB
work_mem = 2MB
maintenance_work_mem = 32MB
max_connections = 30
listen_addresses = 'localhost'
EOF
  systemctl enable postgresql >/dev/null 2>&1 || true
  systemctl restart postgresql
fi

# ── Redis ─────────────────────────────────────────────────────────────────────
if [[ "$WITH_REDIS" == true ]]; then
  echo "==> Redis (localhost only, capped)"
  REDIS_MAX=48mb; (( MEM_MB >= 3000 )) && REDIS_MAX=256mb
  mkdir -p /etc/redis
  cat > /etc/redis/shopnexus.conf <<EOF
# ShopNexus: carts + cache. Keys without TTL (carts) are never evicted; cache keys (with TTL) are.
bind 127.0.0.1 -::1
protected-mode yes
maxmemory $REDIS_MAX
maxmemory-policy volatile-lru
EOF
  grep -q '^include /etc/redis/shopnexus.conf' /etc/redis/redis.conf \
    || echo 'include /etc/redis/shopnexus.conf' >> /etc/redis/redis.conf
  systemctl enable redis-server >/dev/null 2>&1 || true
  systemctl restart redis-server
  redis-cli ping
fi

# ── Elasticsearch 9 (opt-in) ──────────────────────────────────────────────────
if [[ "$WITH_ES" == true ]]; then
  echo "==> Elasticsearch 9 (single node, localhost only)"
  if [[ ! -f /etc/apt/sources.list.d/elastic-9.x.list ]]; then
    curl -fsSL https://artifacts.elastic.co/GPG-KEY-elasticsearch | gpg --dearmor --yes -o /usr/share/keyrings/elastic.gpg
    echo "deb [signed-by=/usr/share/keyrings/elastic.gpg] https://artifacts.elastic.co/packages/9.x/apt stable main" \
      > /etc/apt/sources.list.d/elastic-9.x.list
    apt-get update -qq
  fi
  apt-get install -y -qq elasticsearch >/dev/null
  ES_HEAP=512m; (( MEM_MB >= 8000 )) && ES_HEAP=1g
  echo -e "-Xms$ES_HEAP\n-Xmx$ES_HEAP" > /etc/elasticsearch/jvm.options.d/heap.options
  # Plain HTTP on localhost only — the app is the only client; never expose 9200.
  cat > /etc/elasticsearch/elasticsearch.yml <<'EOF'
cluster.name: shopnexus
path.data: /var/lib/elasticsearch
path.logs: /var/log/elasticsearch
network.host: 127.0.0.1
http.port: 9200
discovery.type: single-node
xpack.security.enabled: false
xpack.security.enrollment.enabled: false
xpack.security.http.ssl.enabled: false
xpack.security.transport.ssl.enabled: false
xpack.ml.enabled: false
EOF
  sysctl -q -w vm.max_map_count=262144
  echo 'vm.max_map_count=262144' > /etc/sysctl.d/99-elasticsearch.conf
  systemctl daemon-reload
  systemctl enable elasticsearch >/dev/null 2>&1 || true
  systemctl restart elasticsearch
  echo "    $(curl -fsS --max-time 60 --retry 10 --retry-delay 5 --retry-connrefused http://127.0.0.1:9200 | grep '"number"' | tr -d ' ,')"
fi

# ── Prometheus + Grafana (opt-in) ─────────────────────────────────────────────
if [[ "$WITH_MON" == true ]]; then
  echo "==> Prometheus (localhost:9090, 7-day retention)"
  apt-get install -y -qq --no-install-recommends prometheus >/dev/null
  cat > /etc/prometheus/prometheus.yml <<'EOF'
global:
  scrape_interval: 15s
  evaluation_interval: 15s
scrape_configs:
  - job_name: shopnexus-api
    metrics_path: /actuator/prometheus
    static_configs:
      - targets: ["127.0.0.1:8081"]
        labels: { deployment: oci-vm }
EOF
  echo 'ARGS="--web.listen-address=127.0.0.1:9090 --storage.tsdb.retention.time=7d"' > /etc/default/prometheus
  systemctl enable prometheus >/dev/null 2>&1 || true
  systemctl restart prometheus

  echo "==> Grafana (port 3000, ShopNexus dashboard provisioned)"
  if [[ ! -f /etc/apt/sources.list.d/grafana.list ]]; then
    curl -fsSL https://apt.grafana.com/gpg.key | gpg --dearmor --yes -o /usr/share/keyrings/grafana.gpg
    echo "deb [signed-by=/usr/share/keyrings/grafana.gpg] https://apt.grafana.com stable main" \
      > /etc/apt/sources.list.d/grafana.list
    apt-get update -qq
  fi
  apt-get install -y -qq grafana >/dev/null
  mkdir -p /etc/grafana/provisioning/datasources /etc/grafana/provisioning/dashboards /var/lib/grafana/dashboards
  cat > /etc/grafana/provisioning/datasources/prometheus.yml <<'EOF'
apiVersion: 1
datasources:
  - name: Prometheus
    uid: prometheus
    type: prometheus
    access: proxy
    url: http://127.0.0.1:9090
    isDefault: true
    editable: false
EOF
  cat > /etc/grafana/provisioning/dashboards/shopnexus.yml <<'EOF'
apiVersion: 1
providers:
  - name: ShopNexus
    folder: ShopNexus
    type: file
    disableDeletion: false
    allowUiUpdates: true
    options:
      path: /var/lib/grafana/dashboards
EOF
  if [[ -f "$SRC_DIR/monitoring/shopnexus-overview.json" ]]; then
    cp "$SRC_DIR/monitoring/shopnexus-overview.json" /var/lib/grafana/dashboards/
    chown -R grafana:grafana /var/lib/grafana/dashboards
  else
    echo "    (dashboard JSON not found next to this script — import monitoring/grafana/dashboards/shopnexus-overview.json by hand)"
  fi
  # Signup off; admin password is generated once and printed (Grafana default admin/admin is never left in place).
  sed -i 's/^;\?allow_sign_up = .*/allow_sign_up = false/' /etc/grafana/grafana.ini
  systemctl enable grafana-server >/dev/null 2>&1 || true
  systemctl restart grafana-server
  if [[ ! -f /etc/grafana/.shopnexus-admin-set ]]; then
    sleep 10
    GF_PASS="$(openssl rand -hex 10)"
    grafana cli --homepath /usr/share/grafana --config /etc/grafana/grafana.ini admin reset-admin-password "$GF_PASS" >/dev/null 2>&1 \
      || grafana-cli --homepath /usr/share/grafana --config /etc/grafana/grafana.ini admin reset-admin-password "$GF_PASS" >/dev/null
    touch /etc/grafana/.shopnexus-admin-set
    echo "    Grafana login (shown ONCE): admin / $GF_PASS"
  fi
fi

echo
echo "✓ Runtime ready on ${MEM_MB} MB RAM: Java$([[ $WITH_POSTGRES == true ]] && echo ' + PostgreSQL')$([[ $WITH_REDIS == true ]] && echo ' + Redis')$([[ $WITH_ES == true ]] && echo ' + Elasticsearch')$([[ $WITH_MON == true ]] && echo ' + Prometheus/Grafana')"
