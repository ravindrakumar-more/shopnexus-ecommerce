#!/usr/bin/env bash
# Builds ONE runnable jar (React/Vite storefront + admin UI + Spring Boot API) on your dev machine — no Docker.
# Mirrors the repository-root Dockerfile: `vite build` → copied into shopnexus-api/src/main/resources/static →
# packaged into the Spring Boot jar (SpaWebConfig serves index.html for client-side routes).
#
#   ./oci-deploy/build-jar.sh                # local-auth login screen (no Auth0)
#   VITE_AUTH0_DOMAIN=<tenant>.auth0.com VITE_AUTH0_CLIENT_ID=<id> ./oci-deploy/build-jar.sh   # Auth0 login
#   ./oci-deploy/build-jar.sh --no-install   # reuse existing shopnexus-ui/node_modules
#
# VITE_* values are PUBLIC (baked into the browser bundle) — never put secrets in them.
# Output: oci-deploy/dist/shopnexus-api.jar (git-ignored) → copy it to the server with deploy.sh
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
UI_DIR="$ROOT/shopnexus-ui"
API_DIR="$ROOT/shopnexus-api"
STATIC_DIR="$API_DIR/src/main/resources/static"
DIST_DIR="$ROOT/oci-deploy/dist"
INSTALL=true

for arg in "$@"; do
  case "$arg" in
    --no-install) INSTALL=false ;;
    -h|--help) sed -n '2,12p' "$0"; exit 0 ;;
    *) echo "unknown option: $arg" >&2; exit 1 ;;
  esac
done

command -v npm >/dev/null || { echo "npm is required (Node 20.19+ / 22+)" >&2; exit 1; }

# The API needs JDK 25. If the default java is older, pick an installed JDK 25 (macOS java_home).
java_major() { "$1" -version 2>&1 | awk -F'"' '/version/{split($2,v,"."); print v[1]; exit}'; }
if [[ -z "${JAVA_HOME:-}" || "$(java_major "$JAVA_HOME/bin/java")" -lt 25 ]]; then
  if [[ "$(java_major java 2>/dev/null || echo 0)" -lt 25 ]]; then
    if [[ -x /usr/libexec/java_home ]] && jh="$(/usr/libexec/java_home -v 25 2>/dev/null)"; then
      export JAVA_HOME="$jh"
    else
      echo "JDK 25 is required: install it or set JAVA_HOME to a JDK 25." >&2
      exit 1
    fi
  else
    unset JAVA_HOME
  fi
fi
echo "Using Java: $( ( [[ -n "${JAVA_HOME:-}" ]] && "$JAVA_HOME/bin/java" -version || java -version ) 2>&1 | head -1)"

# The static dir is generated, never hand-written. Refuse to clobber something unexpected.
if [[ -e "$STATIC_DIR" && ! -f "$STATIC_DIR/.generated-by-build-jar" ]]; then
  echo "$STATIC_DIR already exists and was not created by this script — move it away first." >&2
  exit 1
fi
cleanup() { rm -rf "$STATIC_DIR"; }
trap cleanup EXIT

echo "==> 1/3 Building UI (same-origin API, $([[ -n "${VITE_AUTH0_DOMAIN:-}" ]] && echo "Auth0 login" || echo "local-auth login"))"
cd "$UI_DIR"
if [[ "$INSTALL" == true || ! -d node_modules ]]; then
  npm ci --no-audit --no-fund
fi
rm -rf dist
VITE_API_BASE_URL="" \
VITE_AUTH0_DOMAIN="${VITE_AUTH0_DOMAIN:-}" \
VITE_AUTH0_CLIENT_ID="${VITE_AUTH0_CLIENT_ID:-}" \
VITE_AUTH0_AUDIENCE="${VITE_AUTH0_AUDIENCE:-https://api.shopnexus.app}" \
  npm run build
[[ -f dist/index.html ]] || { echo "UI build failed: dist/index.html missing" >&2; exit 1; }

echo "==> 2/3 Copying UI into Spring Boot static resources"
rm -rf "$STATIC_DIR"
mkdir -p "$STATIC_DIR"
cp -R dist/. "$STATIC_DIR/"
touch "$STATIC_DIR/.generated-by-build-jar"

echo "==> 3/3 Packaging Spring Boot jar (tests skipped: they need Docker/Testcontainers)"
cd "$API_DIR"
./mvnw -B -q package -DskipTests

JAR="$(ls target/shopnexus-api-*.jar 2>/dev/null | grep -v -- '-plain\|\.original' | head -1 || true)"
[[ -n "$JAR" && -f "$JAR" ]] || { echo "jar not found in $API_DIR/target" >&2; exit 1; }
if ! unzip -l "$JAR" | grep "BOOT-INF/classes/static/index.html" >/dev/null; then
  echo "jar does not contain the UI (BOOT-INF/classes/static/index.html)" >&2
  exit 1
fi

mkdir -p "$DIST_DIR"
cp "$JAR" "$DIST_DIR/shopnexus-api.jar"
echo
echo "✓ Built $(du -h "$DIST_DIR/shopnexus-api.jar" | cut -f1)  $DIST_DIR/shopnexus-api.jar"
echo "  Next: ./oci-deploy/deploy.sh ubuntu@<VM_IP> [-i ~/.ssh/key]"
