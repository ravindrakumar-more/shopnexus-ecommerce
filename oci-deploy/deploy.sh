#!/usr/bin/env bash
# Copies the jar built by build-jar.sh to the VM, restarts the service and waits until it is healthy.
#
#   ./oci-deploy/deploy.sh ubuntu@<VM_IP> --setup [-i key] [setup options]   # first time (runs setup-vm.sh)
#   ./oci-deploy/deploy.sh ubuntu@<VM_IP> [-i key]                           # updates
#   ./oci-deploy/deploy.sh ubuntu@<VM_IP> --rollback                         # previous jar
#
# Setup options (passed to setup-vm.sh): --public-url URL, --with-elasticsearch, --with-monitoring, --all, --force,
#   --no-postgres, --no-redis, --external-elasticsearch   (see setup-vm.sh / README.md)
#
# VM layout: /techravi-apps/shopnexus-api.jar (latest), /techravi-apps/env/shopnexus.env,
# /techravi-apps/{start,stop,restart}-shopnexus.sh. Previous jar: /techravi-apps/shopnexus-api.jar.prev
# (a rollback does not undo Flyway migrations already applied by the newer version).
# Use ubuntu@ (or opc@), not root@: OCI blocks direct root SSH login by default.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JAR="$ROOT/oci-deploy/dist/shopnexus-api.jar"
APP=shopnexus
PORT=8081
HOST=""
SETUP=false
ROLLBACK=false
PUBLIC_URL=""
SETUP_ARGS=()
SSH_OPTS=(-o ServerAliveInterval=30)

while [[ $# -gt 0 ]]; do
  case "$1" in
    --setup) SETUP=true; shift ;;
    --rollback) ROLLBACK=true; shift ;;
    --public-url) PUBLIC_URL="${2:-}"; shift 2 ;;
    --with-elasticsearch|--with-monitoring|--all|--force|--no-postgres|--no-redis|--external-elasticsearch)
      SETUP_ARGS+=("$1"); shift ;;
    -i) SSH_OPTS+=(-i "${2:-}"); shift 2 ;;
    -h|--help) sed -n '2,15p' "$0"; exit 0 ;;
    -*) echo "unknown option: $1" >&2; exit 1 ;;
    *) HOST="$1"; shift ;;
  esac
done
[[ -n "$HOST" ]] || { echo "usage: $0 user@host [--setup [options]] [-i key] [--rollback]" >&2; exit 1; }

remote() { ssh "${SSH_OPTS[@]}" "$HOST" "$@"; }

if [[ "$SETUP" == true ]]; then
  [[ -z "$PUBLIC_URL" ]] && PUBLIC_URL="http://${HOST#*@}:$PORT"
  echo "==> Running one-time VM setup on $HOST (public URL $PUBLIC_URL) ${SETUP_ARGS[*]:-}"
  remote 'rm -rf /tmp/shopnexus-setup && mkdir -p /tmp/shopnexus-setup/monitoring'
  scp "${SSH_OPTS[@]}" "$ROOT"/oci-deploy/{setup-vm,env-setup,start-shopnexus,stop-shopnexus,restart-shopnexus}.sh \
    "$HOST:/tmp/shopnexus-setup/"
  scp "${SSH_OPTS[@]}" "$ROOT/monitoring/grafana/dashboards/shopnexus-overview.json" "$HOST:/tmp/shopnexus-setup/monitoring/"
  args="--public-url $(printf '%q' "$PUBLIC_URL")"
  for a in "${SETUP_ARGS[@]:-}"; do [[ -n "$a" ]] && args+=" $a"; done
  ssh -t "${SSH_OPTS[@]}" "$HOST" "sudo bash /tmp/shopnexus-setup/setup-vm.sh $args && rm -rf /tmp/shopnexus-setup"
fi

if [[ "$ROLLBACK" == true ]]; then
  echo "==> Rolling back to previous jar"
  remote 'set -e; test -f /techravi-apps/shopnexus-api.jar.prev || { echo "no previous jar" >&2; exit 1; }
          sudo cp -p /techravi-apps/shopnexus-api.jar.prev /techravi-apps/shopnexus-api.jar
          sudo systemctl restart shopnexus'
else
  [[ -f "$JAR" ]] || { echo "No jar at $JAR — run ./oci-deploy/build-jar.sh first." >&2; exit 1; }
  echo "==> Uploading $(du -h "$JAR" | cut -f1) jar to $HOST"
  scp "${SSH_OPTS[@]}" "$JAR" "$HOST:/tmp/shopnexus-api.jar.new"
  scp "${SSH_OPTS[@]}" "$ROOT"/oci-deploy/{start,stop,restart}-shopnexus.sh "$HOST:/tmp/"
  echo "==> Copying into /techravi-apps and restarting"
  # Only copies files into the existing admin-created folders; the folders themselves are never changed.
  remote 'set -e
          test -d /techravi-apps || { echo "/techravi-apps does not exist on the VM" >&2; exit 1; }
          place() { sudo cp "$1" "$2"; sudo chown --reference=/techravi-apps "$2"; sudo chmod "$3" "$2"; }
          cd /techravi-apps
          if [ -f shopnexus-api.jar ]; then sudo cp -p shopnexus-api.jar shopnexus-api.jar.prev; fi
          place /tmp/shopnexus-api.jar.new /techravi-apps/shopnexus-api.jar 644
          for f in start-shopnexus.sh stop-shopnexus.sh restart-shopnexus.sh; do place /tmp/$f /techravi-apps/$f 755; rm -f /tmp/$f; done
          rm -f /tmp/shopnexus-api.jar.new
          sudo systemctl restart shopnexus'
fi

echo "==> Waiting for readiness (first start with migrations can take 1–3 min on 1 OCPU)"
for _ in $(seq 1 60); do
  if remote "curl -fsS --max-time 3 http://127.0.0.1:$PORT/actuator/health/readiness" 2>/dev/null | grep UP >/dev/null; then
    echo "✓ ShopNexus is UP on $HOST (port $PORT)"
    exit 0
  fi
  sleep 5
done

echo "✗ Not healthy after 5 minutes. Last log lines:" >&2
remote "sudo journalctl -u $APP -n 60 --no-pager" >&2 || true
echo "Roll back with: $0 $HOST --rollback" >&2
exit 1
