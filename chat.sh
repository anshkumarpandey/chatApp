#!/usr/bin/env bash
# Start chat server (with firewall + port forwarding) or client.
# Network rules are removed automatically when the server stops.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
OUT="$ROOT/out"
LIB="$ROOT/lib/mysql-connector-j-9.1.0.jar"
CP="$OUT:$LIB"
CHAT_PORT="${CHAT_PORT:-5000}"

FIREWALL_ADDED=false
UPNP_ADDED=false
SERVER_PID=""
NGROK_PID=""
NGROK_STARTED=false
LOCAL_IP=""
CLEANUP_DONE=false

NGROK_API="http://127.0.0.1:4040/api/tunnels"
NGROK_API_READY_MAX=30
NGROK_TUNNEL_WAIT_MAX=30
SERVER_READY_MAX=20

info()  { echo "[INFO] $*"; }
ok()    { echo "[OK]   $*"; }
warn()  { echo "[WARN] $*"; }
error() { echo "[ERROR] $*" >&2; }

cleanup() {
  if [[ "$CLEANUP_DONE" == true ]]; then
    return 0
  fi
  CLEANUP_DONE=true

  info "Cleaning up network access..."

  stop_ngrok

  if [[ "$UPNP_ADDED" == true ]] && command -v upnpc &>/dev/null; then
    upnpc -d "$CHAT_PORT" TCP &>/dev/null && ok "Port forwarding removed (UPnP)" || true
  fi

  if [[ "$FIREWALL_ADDED" == true ]]; then
    if command -v ufw &>/dev/null; then
      sudo ufw delete allow "${CHAT_PORT}/tcp" &>/dev/null && ok "Firewall rule removed (ufw)" || true
    elif command -v firewall-cmd &>/dev/null; then
      sudo firewall-cmd --remove-port="${CHAT_PORT}/tcp" --permanent &>/dev/null || true
      sudo firewall-cmd --remove-port="${CHAT_PORT}/tcp" &>/dev/null && ok "Firewall rule removed (firewalld)" || true
    fi
  fi

  if [[ -n "$SERVER_PID" ]] && kill -0 "$SERVER_PID" 2>/dev/null; then
    kill "$SERVER_PID" 2>/dev/null || true
    wait "$SERVER_PID" 2>/dev/null || true
    ok "Java server stopped (PID ${SERVER_PID})"
  fi
  SERVER_PID=""
}

enable_cleanup_trap() {
  trap cleanup EXIT INT TERM
}

compile() {
  if ! command -v java &>/dev/null || ! command -v javac &>/dev/null; then
    error "Java JDK 17+ required."
    exit 1
  fi
  if [[ ! -f "$LIB" ]]; then
    error "Missing $LIB"
    exit 1
  fi
  mkdir -p "$OUT"
  find "$ROOT/src" -name "*.java" > "$OUT/sources.txt"
  javac -d "$OUT" -cp "$LIB" @"$OUT/sources.txt"
}

get_local_ip() {
  LOCAL_IP=$(ip -4 route get 1.1.1.1 2>/dev/null | awk '{for (i=1;i<=NF;i++) if ($i=="src") print $(i+1)}' || true)
  if [[ -z "$LOCAL_IP" ]]; then
    LOCAL_IP=$(hostname -I 2>/dev/null | awk '{print $1}')
  fi
}

port_in_use() {
  if command -v ss &>/dev/null; then
    ss -tln 2>/dev/null | grep -q ":${CHAT_PORT} "
    return
  fi
  if command -v netstat &>/dev/null; then
    netstat -tln 2>/dev/null | grep -q ":${CHAT_PORT} "
    return
  fi
  return 1
}

open_firewall() {
  if command -v ufw &>/dev/null; then
    if sudo ufw status 2>/dev/null | grep -qi "Status: active"; then
      if ! sudo ufw status numbered 2>/dev/null | grep -q "${CHAT_PORT}/tcp"; then
        sudo ufw allow "${CHAT_PORT}/tcp" comment 'ChatApplication'
        FIREWALL_ADDED=true
        ok "Firewall opened: port ${CHAT_PORT}/tcp (ufw)"
      else
        ok "Firewall: port ${CHAT_PORT}/tcp already open"
      fi
      return
    fi
    warn "ufw is installed but not active — skipping"
    return
  fi

  if command -v firewall-cmd &>/dev/null; then
    if sudo firewall-cmd --state 2>/dev/null | grep -qi running; then
      if ! sudo firewall-cmd --list-ports 2>/dev/null | grep -q "${CHAT_PORT}/tcp"; then
        sudo firewall-cmd --add-port="${CHAT_PORT}/tcp" --permanent
        sudo firewall-cmd --add-port="${CHAT_PORT}/tcp"
        FIREWALL_ADDED=true
        ok "Firewall opened: port ${CHAT_PORT}/tcp (firewalld)"
      else
        ok "Firewall: port ${CHAT_PORT}/tcp already open"
      fi
      return
    fi
  fi

  warn "No active firewall manager found (ufw/firewalld). Open port ${CHAT_PORT} manually if needed."
}

open_port_forward() {
  get_local_ip
  if [[ -z "$LOCAL_IP" ]]; then
    warn "Could not detect local IP — port forwarding skipped"
    return
  fi

  if command -v upnpc &>/dev/null; then
    if upnpc -a "$LOCAL_IP" "$CHAT_PORT" "$CHAT_PORT" TCP 2>/dev/null | grep -qi "is redirected"; then
      UPNP_ADDED=true
      ok "Port forwarding: ${CHAT_PORT} -> ${LOCAL_IP}:${CHAT_PORT} (UPnP)"
    elif upnpc -a "$LOCAL_IP" "$CHAT_PORT" "$CHAT_PORT" TCP &>/dev/null; then
      UPNP_ADDED=true
      ok "Port forwarding: ${CHAT_PORT} -> ${LOCAL_IP}:${CHAT_PORT} (UPnP)"
    else
      warn "UPnP failed — forward port ${CHAT_PORT} to ${LOCAL_IP} in your router manually"
    fi
  else
    warn "Install miniupnpc for auto port forward: sudo apt install miniupnpc"
    warn "Or forward port ${CHAT_PORT} -> ${LOCAL_IP} in your router manually"
  fi
}

ngrok_is_installed() {
  command -v ngrok &>/dev/null
}

ngrok_is_authenticated() {
  ngrok config check &>/dev/null
}

check_ngrok_prerequisites() {
  if ! ngrok_is_installed; then
    warn "Ngrok is not installed."
    echo "Install it first."
    return 1
  fi
  if ! ngrok_is_authenticated; then
    warn "Ngrok is not authenticated."
    echo "Run: ngrok config add-authtoken YOUR_TOKEN"
    return 1
  fi
  return 0
}

curl_available() {
  command -v curl &>/dev/null
}

fetch_ngrok_public_endpoint() {
  local response public_url

  if ! curl_available; then
    warn "curl is not installed — cannot query ngrok API"
    return 1
  fi

  response=$(curl -sf --max-time 5 "${NGROK_API}" 2>/dev/null) || return 1

  if command -v jq &>/dev/null; then
    public_url=$(jq -r '.tunnels[] | select(.proto=="tcp") | .public_url' <<< "$response" | head -1)
  else
    public_url=$(
      printf '%s' "$response" \
        | grep -oE '"public_url":"tcp://[^"]*"' \
        | head -1 \
        | sed -E 's/.*"public_url":"tcp:\/\/([^"]+)".*/\1/'
    )
  fi

  if [[ -z "$public_url" || "$public_url" == "null" ]]; then
    return 1
  fi

  printf '%s\n' "$public_url"
}

display_ngrok_address() {
  local host="$1"
  local port="$2"

  echo ""
  echo "========================================="
  echo "Public Chat Server"
  echo "========================================="
  echo ""
  echo "Host : ${host}"
  echo "Port : ${port}"
  echo ""
  echo "========================================="
  echo ""
  ok "Remote clients: ./chat.sh client ${host} ${port}"
}

fetch_and_display_ngrok_address() {
  local i=0
  local endpoint host port

  while (( i < NGROK_TUNNEL_WAIT_MAX )); do
    endpoint=$(fetch_ngrok_public_endpoint) || endpoint=""
    if [[ -n "$endpoint" && "$endpoint" == *:* ]]; then
      host="${endpoint%:*}"
      port="${endpoint##*:}"
      display_ngrok_address "$host" "$port"
      return 0
    fi
    sleep 1
    i=$((i + 1))
  done

  warn "Timed out waiting for ngrok TCP tunnel address"
  return 1
}

wait_for_ngrok_api() {
  local i=0

  if ! curl_available; then
    warn "curl is not installed — cannot verify ngrok API"
    return 1
  fi

  while (( i < NGROK_API_READY_MAX )); do
    if curl -sf --max-time 2 "${NGROK_API}" &>/dev/null; then
      return 0
    fi
    if [[ -n "$NGROK_PID" ]] && ! kill -0 "$NGROK_PID" 2>/dev/null; then
      error "Ngrok process exited unexpectedly"
      return 1
    fi
    sleep 1
    i=$((i + 1))
  done

  error "Ngrok API not ready after ${NGROK_API_READY_MAX}s (http://127.0.0.1:4040)"
  return 1
}

stop_ngrok() {
  if [[ "$NGROK_STARTED" == true && -n "$NGROK_PID" ]] && kill -0 "$NGROK_PID" 2>/dev/null; then
    kill "$NGROK_PID" 2>/dev/null || true
    wait "$NGROK_PID" 2>/dev/null || true
    ok "Ngrok tunnel stopped (PID ${NGROK_PID})"
  fi
  NGROK_PID=""
  NGROK_STARTED=false
}

start_ngrok_tunnel() {
  if ! check_ngrok_prerequisites; then
    return 1
  fi

  if curl_available && curl -sf --max-time 2 "${NGROK_API}" &>/dev/null; then
    if pgrep -x ngrok &>/dev/null; then
      warn "Ngrok appears to be already running — attempting to reuse existing tunnel"
      if fetch_and_display_ngrok_address; then
        return 0
      fi
      warn "No usable TCP tunnel found in the running ngrok instance"
      return 1
    fi
  fi

  info "Starting ngrok TCP tunnel on port ${CHAT_PORT}..."
  ngrok tcp "$CHAT_PORT" --log=stdout >/dev/null 2>&1 &
  NGROK_PID=$!
  NGROK_STARTED=true

  if ! kill -0 "$NGROK_PID" 2>/dev/null; then
    error "Failed to start ngrok process"
    NGROK_STARTED=false
    NGROK_PID=""
    return 1
  fi

  if ! wait_for_ngrok_api; then
    stop_ngrok
    return 1
  fi

  if ! fetch_and_display_ngrok_address; then
    stop_ngrok
    return 1
  fi

  ok "Ngrok tunnel active (PID ${NGROK_PID})"
  return 0
}

wait_for_java_server() {
  local i=0

  while (( i < SERVER_READY_MAX )); do
    if ! kill -0 "$SERVER_PID" 2>/dev/null; then
      error "Java server process exited during startup"
      return 1
    fi
    if port_in_use; then
      ok "Java server listening on port ${CHAT_PORT} (PID ${SERVER_PID})"
      return 0
    fi
    sleep 1
    i=$((i + 1))
  done

  error "Java server did not become ready on port ${CHAT_PORT} within ${SERVER_READY_MAX}s"
  return 1
}

start_java_server_background() {
  if port_in_use; then
    error "Port ${CHAT_PORT} is already in use — choose another port or stop the conflicting process"
    exit 1
  fi

  java -cp "$CP" com.chatapp.server.ChatServer "$CHAT_PORT" &
  SERVER_PID=$!

  if ! wait_for_java_server; then
    if [[ -n "$SERVER_PID" ]] && kill -0 "$SERVER_PID" 2>/dev/null; then
      kill "$SERVER_PID" 2>/dev/null || true
      wait "$SERVER_PID" 2>/dev/null || true
    fi
    SERVER_PID=""
    exit 1
  fi
}

run_server() {
  CHAT_PORT="${1:-$CHAT_PORT}"
  enable_cleanup_trap
  info "=== Chat Server (port ${CHAT_PORT}) ==="
  compile
  open_firewall
  open_port_forward
  info "Starting server... (close the server window or press Ctrl+C to stop)"
  start_java_server_background
  start_ngrok_tunnel || warn "Continuing without ngrok public tunnel"
  wait "$SERVER_PID" 2>/dev/null || true
  SERVER_PID=""
}

run_client() {
  compile
  if [[ $# -ge 2 ]]; then
    info "Connecting to $1:$2"
    java -cp "$CP" com.chatapp.client.ChatClientApp "$1" "$2"
  elif [[ $# -eq 1 ]]; then
    info "Connecting to $1:${CHAT_PORT}"
    java -cp "$CP" com.chatapp.client.ChatClientApp "$1" "$CHAT_PORT"
  else
    info "Starting client — enter server IP in the window"
    java -cp "$CP" com.chatapp.client.ChatClientApp
  fi
}

run_both() {
  CHAT_PORT="${1:-$CHAT_PORT}"
  enable_cleanup_trap
  info "=== Server + local client (port ${CHAT_PORT}) ==="
  compile
  open_firewall
  open_port_forward
  start_java_server_background
  start_ngrok_tunnel || warn "Continuing without ngrok public tunnel"

  info "Starting local client..."
  java -cp "$CP" com.chatapp.client.ChatClientApp localhost "$CHAT_PORT" || true

  info "Client closed — stopping server..."
  if [[ -n "$SERVER_PID" ]] && kill -0 "$SERVER_PID" 2>/dev/null; then
    kill "$SERVER_PID" 2>/dev/null || true
    wait "$SERVER_PID" 2>/dev/null || true
  fi
  SERVER_PID=""
}

show_help() {
  cat <<EOF
Chat Application launcher

  ./chat.sh              Start server (+ firewall + port forward, auto cleanup on exit)
  ./chat.sh server       Same as above
  ./chat.sh server 5000    Server on custom port
  ./chat.sh both           Server + local client on this PC
  ./chat.sh client         Open client (enter server IP in UI)
  ./chat.sh client <ip>    Connect to server IP
  ./chat.sh client <ip> 5000

On exit the script removes:
  - Ngrok TCP tunnel (if started)
  - UPnP port forwarding (if router supports it)
  - Temporary firewall rule it added
  - Background Java server process (if applicable)

Environment:
  CHAT_PORT=5000         Default port

Host:    ./chat.sh
Friend:  ./chat.sh client YOUR_PUBLIC_IP
         ./chat.sh client NGROK_HOST NGROK_PORT

Features

✓ Compile project
✓ Firewall automation
✓ UPnP automation
✓ Automatic cleanup
✓ Ngrok TCP tunnel
✓ Public Internet access
✓ Local network access
EOF
}

main() {
  cd "$ROOT"
  case "${1:-server}" in
    server|host|"")    run_server "${2:-$CHAT_PORT}" ;;
    both|all)          run_both "${2:-$CHAT_PORT}" ;;
    client|connect)    shift; run_client "$@" ;;
    help|-h|--help)    show_help ;;
    *)
      error "Unknown: $1"
      show_help
      exit 1
      ;;
  esac
}

main "$@"
