#!/usr/bin/env bash
# Run on the Minikube host: makes the ingress reachable from the LAN on port 8080.
# Usage: expose.sh start|stop|status
set -euo pipefail

PORT="${PORT:-8080}"
PID_FILE="$HOME/.fx-invoice-forward.pid"
LOG_FILE="$HOME/.fx-invoice-forward.log"

running() { [ -f "$PID_FILE" ] && kill -0 "$(cat "$PID_FILE")" 2>/dev/null; }

case "${1:-}" in
  start)
    if running; then echo "already running"; exit 0; fi
    if ss -ltn | grep -q ":$PORT "; then echo "port $PORT is already in use" >&2; exit 1; fi
    # own process group, so that stop also ends the kubectl child of minikube
    setsid nohup minikube kubectl -- port-forward --address 0.0.0.0 \
      -n ingress-nginx service/ingress-nginx-controller "$PORT:80" >"$LOG_FILE" 2>&1 </dev/null &
    echo $! >"$PID_FILE"
    sleep 3
    if ! running; then cat "$LOG_FILE" >&2; exit 1; fi
    echo "forwarding port $PORT to the ingress"
    ;;
  stop)
    if running; then kill -- "-$(cat "$PID_FILE")"; fi
    rm -f "$PID_FILE"
    echo "stopped"
    ;;
  status)
    if running; then echo "running on port $PORT"; else echo "not running"; fi
    ;;
  *)
    echo "usage: $0 start|stop|status" >&2
    exit 1
    ;;
esac
