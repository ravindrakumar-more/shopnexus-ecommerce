#!/usr/bin/env bash
# Restarts ShopNexus on the VM (e.g. after editing /techravi-apps/env/shopnexus.env or copying a new jar
# into /techravi-apps).  Usage: /techravi-apps/restart-shopnexus.sh
set -euo pipefail
DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
"$DIR/stop-shopnexus.sh"
"$DIR/start-shopnexus.sh"
