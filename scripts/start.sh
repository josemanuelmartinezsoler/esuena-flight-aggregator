#!/usr/bin/env bash
# One-command start for whoever reviews the project:  ./scripts/start.sh
# Checks requirements, builds the images one at a time (to protect RAM), starts the
# stack and waits until http://localhost:${ESUENA_HTTP_PORT:-8080} answers.
set -euo pipefail
cd "$(dirname "$0")/.."

PORT="${ESUENA_HTTP_PORT:-8080}"
[ -f .env ] && PORT="$(grep -E '^ESUENA_HTTP_PORT=' .env | cut -d= -f2 || echo "$PORT")" && PORT="${PORT:-8080}"

fail() { echo "✗ $1" >&2; exit 1; }

command -v docker >/dev/null || fail "Docker is missing. Install Docker Desktop (https://docs.docker.com/get-docker/) or, on macOS, 'brew install docker docker-compose docker-buildx colima'."
docker compose version >/dev/null 2>&1 || fail "The 'docker compose' plugin (v2) is missing."
docker buildx version >/dev/null 2>&1 || fail "buildx (BuildKit) is missing; the Dockerfiles use it. Docker Desktop includes it; with Homebrew: 'brew install docker-buildx'."

if ! docker info >/dev/null 2>&1; then
  if command -v colima >/dev/null; then
    echo "→ Starting Colima (4 CPU, 5 GB)…"
    colima start --cpu 4 --memory 5
  else
    fail "The Docker daemon is not answering. Open Docker Desktop and run this script again."
  fi
fi

echo "→ Building images (the first time takes a few minutes)…"
for service in mock-providers ingestion-service search-service frontend; do
  docker compose build "$service"
done

echo "→ Starting the stack…"
docker compose up -d

echo "→ Waiting for http://localhost:${PORT} …"
for _ in $(seq 1 60); do
  if curl -fsS "http://localhost:${PORT}/healthz" >/dev/null 2>&1; then
    echo "✓ Ready: http://localhost:${PORT}  (the first ingestion runs on its own after ~15 s)"
    echo "  Stop: docker compose down   ·   Logs: docker compose logs -f"
    exit 0
  fi
  sleep 3
done
docker compose ps
fail "Timed out. Check 'docker compose logs'."
