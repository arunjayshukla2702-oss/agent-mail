#!/usr/bin/env bash
#
# One-click local launcher for the mail-automation stack + a public Cloudflare URL.
#
#   ./start.sh              → start everything, print the live URL, keep the tunnel
#                             in the foreground (Ctrl+C stops the tunnel only).
#   ./start.sh --detach     → start everything, print the URL, exit (tunnel keeps
#                             running in the background). Use ./stop.sh to stop it.
#   ./start.sh --build      → force a clean rebuild of the app image first.
#   ./start.sh --embeddings → also start the optional BGE-M3 embeddings container.
#
# Designed to be idempotent and safe to re-run: it starts Docker Desktop if it is
# down, brings the compose stack up (building on first run), waits for the app to be
# healthy, kills any stale tunnel, and opens a fresh Cloudflare quick tunnel with
# retries for transient network hiccups. Docker and VS Code can stay open; this
# script never stops your containers.
#
set -uo pipefail

# ---------------------------------------------------------------------------------
# Setup & args
# ---------------------------------------------------------------------------------
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

RUN_DIR="$SCRIPT_DIR/.run"
mkdir -p "$RUN_DIR"
TUNNEL_LOG="$RUN_DIR/tunnel.log"
URL_FILE="$RUN_DIR/tunnel-url.txt"
PID_FILE="$RUN_DIR/tunnel.pid"

DETACH=0
FORCE_BUILD=0
WITH_EMBEDDINGS=0
for arg in "$@"; do
  case "$arg" in
    --detach|-d) DETACH=1 ;;
    --build|-b)  FORCE_BUILD=1 ;;
    --embeddings|-e) WITH_EMBEDDINGS=1 ;;
    -h|--help)
      grep '^#' "$0" | sed 's/^# \{0,1\}//' | sed -n '2,20p'
      exit 0 ;;
    *) echo "Unknown option: $arg (try --help)"; exit 1 ;;
  esac
done

# Colors only when writing to a terminal.
if [ -t 1 ]; then
  BOLD=$'\e[1m'; GREEN=$'\e[32m'; YELLOW=$'\e[33m'; RED=$'\e[31m'; CYAN=$'\e[36m'; RESET=$'\e[0m'
else
  BOLD=""; GREEN=""; YELLOW=""; RED=""; CYAN=""; RESET=""
fi
say()  { echo "${CYAN}▸${RESET} $*"; }
ok()   { echo "${GREEN}✔${RESET} $*"; }
warn() { echo "${YELLOW}!${RESET} $*"; }
die()  { echo "${RED}✖${RESET} $*" >&2; exit 1; }

# ---------------------------------------------------------------------------------
# Resolve the app port from .env (defaults to 8088), and locate tools.
# ---------------------------------------------------------------------------------
PORT="$(grep -E '^SERVER_PORT=' .env 2>/dev/null | tail -1 | cut -d= -f2 | tr -d '[:space:]')"
PORT="${PORT:-8088}"
APP_URL="http://localhost:${PORT}"

# docker compose (v2) vs docker-compose (v1)
if docker compose version >/dev/null 2>&1; then
  DC="docker compose"
elif command -v docker-compose >/dev/null 2>&1; then
  DC="docker-compose"
else
  die "Neither 'docker compose' nor 'docker-compose' found. Install Docker first."
fi

# cloudflared (PATH, or the user-local install we know about)
CLOUDFLARED="$(command -v cloudflared || true)"
[ -z "$CLOUDFLARED" ] && [ -x "$HOME/.local/bin/cloudflared" ] && CLOUDFLARED="$HOME/.local/bin/cloudflared"
[ -z "$CLOUDFLARED" ] && die "cloudflared not found. Install it: https://developers.cloudflare.com/cloudflare-one/connections/connect-networks/downloads/"

# ---------------------------------------------------------------------------------
# 1. Make sure the Docker daemon is up (start Docker Desktop if needed).
# ---------------------------------------------------------------------------------
say "Checking Docker daemon..."
if ! docker info >/dev/null 2>&1; then
  warn "Docker daemon not responding — trying to start Docker Desktop."
  systemctl --user start docker-desktop >/dev/null 2>&1 || true
  for i in $(seq 1 60); do
    docker info >/dev/null 2>&1 && break
    sleep 2
  done
  docker info >/dev/null 2>&1 || die "Docker is still not up. Start Docker Desktop manually and re-run."
fi
ok "Docker is running."

# ---------------------------------------------------------------------------------
# 2. Build (first run or --build) and bring the stack up.
# ---------------------------------------------------------------------------------
PROFILE_ARGS=()
[ "$WITH_EMBEDDINGS" = "1" ] && PROFILE_ARGS=(--profile embeddings)

IMAGE_EXISTS="$(docker images -q mail-automation-app 2>/dev/null)"
if [ "$FORCE_BUILD" = "1" ] || [ -z "$IMAGE_EXISTS" ]; then
  say "Building the app image (this can take a few minutes on first run)..."
  if ! $DC "${PROFILE_ARGS[@]}" build; then
    warn "Build failed (npm/network flake is common here) — retrying once..."
    $DC "${PROFILE_ARGS[@]}" build || die "Build failed twice. Check output above."
  fi
  ok "Image built."
fi

STACK_LABEL="postgres, redis, kafka, app"; [ "$WITH_EMBEDDINGS" = "1" ] && STACK_LABEL="$STACK_LABEL, embeddings"
say "Starting the stack (${STACK_LABEL})..."
$DC "${PROFILE_ARGS[@]}" up -d || die "docker compose up failed."
ok "Containers started."

# ---------------------------------------------------------------------------------
# 3. Wait for the app to be healthy.
# ---------------------------------------------------------------------------------
say "Waiting for the app to become healthy on ${APP_URL} ..."
APP_CID="$($DC ps -q app 2>/dev/null)"
HEALTHY=0
for i in $(seq 1 60); do   # up to ~5 min
  if [ -n "$APP_CID" ]; then
    STATUS="$(docker inspect --format='{{if .State.Health}}{{.State.Health.Status}}{{else}}none{{end}}' "$APP_CID" 2>/dev/null || echo none)"
  else
    STATUS="none"
  fi
  if [ "$STATUS" = "healthy" ]; then HEALTHY=1; break; fi
  if [ "$STATUS" = "unhealthy" ]; then
    warn "Container reports unhealthy; showing last logs:"; docker logs --tail 30 "$APP_CID" 2>&1 | sed 's/^/    /'
    break
  fi
  # No healthcheck defined? fall back to hitting the port directly.
  if [ "$STATUS" = "none" ] && curl -fsS -o /dev/null --max-time 3 "$APP_URL/"; then HEALTHY=1; break; fi
  sleep 5
done

if [ "$HEALTHY" != "1" ]; then
  curl -fsS -o /dev/null --max-time 5 "$APP_URL/" && HEALTHY=1
fi
[ "$HEALTHY" = "1" ] || die "App did not come up on ${APP_URL}. Check: $DC logs app"
ok "App is healthy: $(curl -sS -o /dev/null -w 'HTTP %{http_code}' "$APP_URL/")  →  ${APP_URL}"

# ---------------------------------------------------------------------------------
# 4. (Re)start the Cloudflare quick tunnel, with retries for transient failures.
# ---------------------------------------------------------------------------------
say "Cleaning up any previous tunnel for port ${PORT}..."
pkill -f "cloudflared tunnel --url ${APP_URL}" 2>/dev/null && sleep 1 || true

say "Opening a Cloudflare tunnel..."
URL=""
for attempt in 1 2 3 4; do
  : > "$TUNNEL_LOG"
  nohup "$CLOUDFLARED" tunnel --url "$APP_URL" --no-autoupdate >"$TUNNEL_LOG" 2>&1 &
  CF_PID=$!
  for i in $(seq 1 25); do
    URL="$(grep -oE 'https://[a-z0-9-]+\.trycloudflare\.com' "$TUNNEL_LOG" | head -1 || true)"
    [ -n "$URL" ] && break
    kill -0 "$CF_PID" 2>/dev/null || break   # process died early
    sleep 1
  done
  [ -n "$URL" ] && break
  warn "Attempt ${attempt} failed (transient network/DNS). Retrying..."
  kill "$CF_PID" 2>/dev/null || true
  sleep 3
done
[ -n "$URL" ] || { warn "Tunnel log:"; sed 's/^/    /' "$TUNNEL_LOG" >&2; die "Could not establish a Cloudflare tunnel."; }

echo "$CF_PID" > "$PID_FILE"
echo "$URL"     > "$URL_FILE"

# ---------------------------------------------------------------------------------
# 5. Verify the public URL actually serves the app.
# ---------------------------------------------------------------------------------
say "Verifying public URL..."
PUB_CODE="000"
for i in $(seq 1 15); do
  PUB_CODE="$(curl -sS -o /dev/null -w '%{http_code}' --max-time 8 "$URL/" 2>/dev/null || echo 000)"
  case "$PUB_CODE" in 2*|3*) break ;; esac
  sleep 2
done

# ---------------------------------------------------------------------------------
# Banner
# ---------------------------------------------------------------------------------
echo
echo "${BOLD}${GREEN}────────────────────────────────────────────────────────────────${RESET}"
echo "${BOLD}  ✅  mail-automation is LIVE${RESET}"
echo "${BOLD}${GREEN}────────────────────────────────────────────────────────────────${RESET}"
echo "   ${BOLD}Public URL:${RESET}  ${CYAN}${URL}${RESET}   (HTTP ${PUB_CODE})"
echo "   ${BOLD}Local URL: ${RESET}  ${APP_URL}"
echo "   ${BOLD}Login:     ${RESET}  users: monitoring / semitech / tech / compliance / admin / auditor"
echo "                 password: Geniusmail@123"
echo "${BOLD}${GREEN}────────────────────────────────────────────────────────────────${RESET}"
case "$PUB_CODE" in 2*|3*) : ;; *) warn "Public URL returned HTTP ${PUB_CODE} — the tunnel may need a few more seconds to warm up." ;; esac
echo

# ---------------------------------------------------------------------------------
# 6. Foreground (default) or detach.
# ---------------------------------------------------------------------------------
if [ "$DETACH" = "1" ] || [ ! -t 1 ]; then
  ok "Tunnel running in background (PID ${CF_PID}). URL saved to ${URL_FILE}."
  echo "   Stop the tunnel with:  ./stop.sh    (or: kill ${CF_PID})"
  echo "   Docker keeps running — this script never stops your containers."
  exit 0
else
  trap 'echo; say "Stopping tunnel (containers left running)..."; kill '"$CF_PID"' 2>/dev/null; rm -f '"$PID_FILE"'; ok "Tunnel stopped."; exit 0' INT TERM
  ok "Streaming tunnel logs. Press ${BOLD}Ctrl+C${RESET} to stop the tunnel (Docker stays up)."
  echo
  tail -n +1 -f "$TUNNEL_LOG"
fi
