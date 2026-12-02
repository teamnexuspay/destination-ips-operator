#!/usr/bin/env bash

set -Eeuo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT_DIR"

BUILD_ONLY=false
RUN_ONLY=false
SKIP_CONTRACTS=false
SKIP_UI=false

usage() {
  cat <<'EOF'
Usage: ./buildAndRun.sh [options]

Options:
  --build-only       Build and test without starting the application
  --run-only         Start the application without rebuilding
  --skip-contracts   Skip XML contract validation
  --skip-ui          Skip UI install, typecheck, and build
  -h, --help         Show this help
EOF
}

while (($# > 0)); do
  case "$1" in
    --build-only) BUILD_ONLY=true ;;
    --run-only) RUN_ONLY=true ;;
    --skip-contracts) SKIP_CONTRACTS=true ;;
    --skip-ui) SKIP_UI=true ;;
    -h|--help)
      usage
      exit 0
      ;;
    *)
      echo "Unknown option: $1" >&2
      usage >&2
      exit 2
      ;;
  esac
  shift
done

require_command() {
  if ! command -v "$1" >/dev/null 2>&1; then
    echo "Missing required command: $1" >&2
    exit 1
  fi
}

require_command java
require_command python
require_command python3
require_command node
require_command npm
require_command curl
require_command lsof
require_command sort

stop_existing_app() {
  local port pid args
  local -a backend_pids frontend_pids app_pids

  mapfile -t backend_pids < <(lsof -tiTCP:8081 -sTCP:LISTEN | sort -u)
  mapfile -t frontend_pids < <(lsof -tiTCP:5173 -sTCP:LISTEN | sort -u)

  for pid in "${backend_pids[@]}"; do
    args="$(ps -p "$pid" -o args= || true)"
    if [[ "$args" != *com.nexuspay.sourcepsp.SourcePspApplication* ]]; then
      echo "Port 8081 is occupied by a process not recognized as this service (PID $pid): $args" >&2
      echo "Stop it manually before running this helper; no processes were stopped." >&2
      return 1
    fi
  done

  for pid in "${frontend_pids[@]}"; do
    args="$(ps -p "$pid" -o args= || true)"
    if [[ "$args" != *"/ui/node_modules/.bin/vite"* && "$args" != *"vite --host"* ]]; then
      echo "Port 5173 is occupied by a process not recognized as this UI (PID $pid): $args" >&2
      echo "Stop it manually before running this helper; no processes were stopped." >&2
      return 1
    fi
  done

  app_pids=("${backend_pids[@]}" "${frontend_pids[@]}")
  for pid in "${app_pids[@]}"; do
    [[ -n "$pid" ]] || continue
    echo "==> Stopping existing application process $pid"
    kill -TERM "$pid"
  done

  for _ in $(seq 1 20); do
    if [[ -z "$(lsof -tiTCP:8081 -sTCP:LISTEN)" && -z "$(lsof -tiTCP:5173 -sTCP:LISTEN)" ]]; then
      return 0
    fi
    sleep 0.5
  done

  for port in 8081 5173; do
    while IFS= read -r pid; do
      [[ -n "$pid" ]] || continue
      args="$(ps -p "$pid" -o args= || true)"
      if [[ "$port" == 8081 && "$args" == *com.nexuspay.sourcepsp.SourcePspApplication* ]] ||
         [[ "$port" == 5173 && ( "$args" == *"/ui/node_modules/.bin/vite"* || "$args" == *"vite --host"* ) ]]; then
        echo "==> Force-stopping application process $pid on port $port"
        kill -KILL "$pid"
      else
        echo "Port $port remains occupied by an unrecognized process (PID $pid): $args" >&2
        return 1
      fi
    done < <(lsof -tiTCP:"$port" -sTCP:LISTEN | sort -u)
  done

  for _ in $(seq 1 10); do
    if [[ -z "$(lsof -tiTCP:8081 -sTCP:LISTEN)" && -z "$(lsof -tiTCP:5173 -sTCP:LISTEN)" ]]; then
      return 0
    fi
    sleep 0.5
  done

  echo "Could not free application ports 8081 and 5173." >&2
  return 1
}

if [[ "$BUILD_ONLY" != true ]]; then
  stop_existing_app
fi

BUILD_SUCCEEDED=false

build_project() {
  echo "==> Building and testing the Spring service"
  ./gradlew --no-daemon --no-configuration-cache :service:build

  if [[ "$SKIP_UI" != true ]]; then
    echo "==> Installing and validating the React UI"
    (
      cd ui
      npm install
      npm run typecheck
      npm run build
    )
  fi

  if [[ "$SKIP_CONTRACTS" != true ]]; then
    echo "==> Validating XML contract samples"
    python -m pip install --disable-pip-version-check lxml
    python contracts/tools/validate.py inbound contracts/samples/*_inbound.xml
    python contracts/tools/validate.py outbound contracts/samples/*_outbound.xml
  fi

  BUILD_SUCCEEDED=true
}

if [[ "$RUN_ONLY" != true ]]; then
  build_project
elif [[ "$SKIP_UI" == true || "$SKIP_CONTRACTS" == true ]]; then
  echo "Run-only mode ignores --skip-ui and --skip-contracts." >&2
  exit 2
fi

if [[ "$BUILD_ONLY" == true ]]; then
  echo "Build completed successfully."
  exit 0
fi

LOG_DIR="$(mktemp -d /tmp/destination-ips-operator-build-and-run.XXXXXX)"
BACKEND_PID=""
FRONTEND_PID=""

cleanup() {
  echo
  echo "Stopping application..."
  if [[ -n "$FRONTEND_PID" ]] && kill -0 "$FRONTEND_PID" 2>/dev/null; then
    kill "$FRONTEND_PID" 2>/dev/null || true
  fi
  if [[ -n "$BACKEND_PID" ]] && kill -0 "$BACKEND_PID" 2>/dev/null; then
    kill "$BACKEND_PID" 2>/dev/null || true
  fi
  wait "$FRONTEND_PID" 2>/dev/null || true
  wait "$BACKEND_PID" 2>/dev/null || true
  rm -rf "$LOG_DIR"
}
trap cleanup EXIT INT TERM

echo "==> Starting Spring service on http://localhost:8081"
SPRING_PROFILES_ACTIVE=local \
  ./gradlew --no-daemon --no-configuration-cache :service:bootRun \
  >"$LOG_DIR/backend.log" 2>&1 &
BACKEND_PID=$!

echo "==> Starting React UI on http://localhost:5173"
(
  cd ui
  npm run dev:mock -- --host 0.0.0.0
) >"$LOG_DIR/frontend.log" 2>&1 &
FRONTEND_PID=$!

wait_for_url() {
  local name="$1"
  local url="$2"
  local pid="$3"
  local seconds=120

  for _ in $(seq 1 "$seconds"); do
    if ! kill -0 "$pid" 2>/dev/null; then
      echo "$name exited before becoming ready." >&2
      return 1
    fi
    if curl --fail --silent --show-error --max-time 2 "$url" >/dev/null 2>&1; then
      echo "$name is ready: $url"
      return 0
    fi
    sleep 1
  done

  echo "$name did not become ready at $url within ${seconds}s." >&2
  return 1
}

if ! wait_for_url "Backend" "http://localhost:8081/actuator/health/readiness" "$BACKEND_PID"; then
  echo "--- backend log ---" >&2
  tail -n 80 "$LOG_DIR/backend.log" >&2
  exit 1
fi

if ! wait_for_url "UI" "http://localhost:5173/send/country" "$FRONTEND_PID"; then
  echo "--- frontend log ---" >&2
  tail -n 80 "$LOG_DIR/frontend.log" >&2
  exit 1
fi

echo
echo "Application is running."
echo "  UI:        http://localhost:5173/send/country"
echo "  Swagger:   http://localhost:8081/swagger-ui/index.html"
echo "  API docs:  http://localhost:8081/v3/api-docs"
echo "  Readiness: http://localhost:8081/actuator/health/readiness"
echo "Press Ctrl+C to stop."

wait "$BACKEND_PID"
BACKEND_STATUS=$?
wait "$FRONTEND_PID" 2>/dev/null || true
exit "$BACKEND_STATUS"
