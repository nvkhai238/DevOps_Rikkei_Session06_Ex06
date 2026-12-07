#!/usr/bin/env bash
# One-click start: remove old containers, rebuild the images and start the whole system in the background.
# Data in the pg-data volume is kept (no -v).
set -euo pipefail
cd "$(dirname "$0")"

echo ">>> docker compose down --remove-orphans"
docker compose down --remove-orphans

echo ">>> docker compose up -d --build --wait"
# --wait returns only when every service is healthy, and fails if one is not
docker compose up -d --build --quiet-build --wait

docker compose ps --format "table {{.Name}}\t{{.Status}}\t{{.Ports}}"
echo ">>> Banking system is up: http://localhost/api/v1/..."
