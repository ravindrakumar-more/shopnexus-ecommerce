#!/usr/bin/env bash
# Stops ShopNexus on the VM (graceful shutdown).  Usage: /techravi-apps/stop-shopnexus.sh
# It stays stopped until start-shopnexus.sh is run — or the VM reboots (the service is enabled at boot;
# run "sudo systemctl disable shopnexus" to keep it off across reboots).
set -euo pipefail
SERVICE=shopnexus

if ! systemctl is-active --quiet "$SERVICE"; then
  echo "ShopNexus is not running."
  exit 0
fi
sudo systemctl stop "$SERVICE"
echo "✓ ShopNexus stopped"
