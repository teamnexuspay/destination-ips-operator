#!/usr/bin/env bash
# Builds, tests and runs destination-ips-operator locally (in-memory database; no Docker, no UI).
#
#   ./buildAndRun.sh                 build, test, validate the contract samples, then run on http://localhost:8085
#   ./buildAndRun.sh --build-only    build and test only
#   ./buildAndRun.sh --run-only      run without rebuilding
#   ./buildAndRun.sh --skip-contracts
#
# Point it at a NexusPay hub with NEXUSPAY_GATEWAY_URL; at a real destination-sap / destination-psp with
# DESTINATION_SAP_URL / DESTINATION_PSP_URL (unset: simulated).

set -Eeuo pipefail
cd "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

BUILD_ONLY=false
RUN_ONLY=false
SKIP_CONTRACTS=false
for arg in "$@"; do
  case "$arg" in
    --build-only) BUILD_ONLY=true ;;
    --run-only) RUN_ONLY=true ;;
    --skip-contracts) SKIP_CONTRACTS=true ;;
    -h|--help) sed -n '2,10p' "$0"; exit 0 ;;
    *) echo "Unknown option: $arg" >&2; exit 2 ;;
  esac
done

command -v java >/dev/null || { echo "Java 25 is required" >&2; exit 1; }

if [ "$RUN_ONLY" = false ]; then
  ./gradlew --no-daemon :service:build
  if [ "$SKIP_CONTRACTS" = false ]; then
    if command -v python3 >/dev/null && python3 -c 'import lxml' 2>/dev/null; then
      python3 contracts/tools/validate.py inbound contracts/samples/*_inbound.xml
      python3 contracts/tools/validate.py outbound contracts/samples/*_outbound.xml
    else
      echo "Skipping contract sample validation (needs python3 with lxml)"
    fi
  fi
fi

if [ "$BUILD_ONLY" = false ]; then
  echo "Starting on http://localhost:${PORT:-8085} (Swagger: /swagger-ui.html, payments: /ops/payments)"
  exec ./gradlew --no-daemon :service:bootRun
fi
