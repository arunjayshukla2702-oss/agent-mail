#!/usr/bin/env bash
#
# Stop the Cloudflare tunnel started by ./start.sh.
#   ./stop.sh         → stop the tunnel only (containers keep running)
#   ./stop.sh --all   → stop the tunnel AND the docker compose stack
#
set -uo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

PID_FILE="$SCRIPT_DIR/.run/tunnel.pid"
PORT="$(grep -E '^SERVER_PORT=' .env 2>/dev/null | tail -1 | cut -d= -f2 | tr -d '[:space:]')"
PORT="${PORT:-8088}"

# Stop the tunnel (by saved PID, then belt-and-braces by command match).
if [ -f "$PID_FILE" ]; then
  kill "$(cat "$PID_FILE")" 2>/dev/null || true
  rm -f "$PID_FILE"
fi
pkill -f "cloudflared tunnel --url http://localhost:${PORT}" 2>/dev/null || true
echo "✔ Tunnel stopped."

if [ "${1:-}" = "--all" ]; then
  if docker compose version >/dev/null 2>&1; then DC="docker compose"; else DC="docker-compose"; fi
  echo "▸ Stopping docker compose stack..."
  $DC down
  echo "✔ Stack stopped."
fi
