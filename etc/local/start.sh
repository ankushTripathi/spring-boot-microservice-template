#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

if [ ! -f .env ]; then
  cp .env.local.example .env
fi

# Flyway migrations run automatically on Spring Boot startup, no separate step needed.
docker compose up -d --build
