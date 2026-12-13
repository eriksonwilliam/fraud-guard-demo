#!/usr/bin/env bash
# Fumaça do jar empacotado: sobe a aplicação de verdade, confere que liveness e
# readiness respondem UP e que endpoints sensíveis do actuator não estão
# expostos. Uso: scripts/smoke-http.sh [caminho-do-jar]
set -euo pipefail

jar="${1:-$(ls target/fraud-guard-demo-*.jar | grep -v '\.original$' | head -n 1)}"
porta="${SMOKE_HTTP_PORT:-18080}"
base="http://127.0.0.1:$porta"
log="$(mktemp)"

java -jar "$jar" --server.port="$porta" >"$log" 2>&1 &
servidor=$!
trap 'kill "$servidor" 2>/dev/null || true; rm -f "$log"' EXIT

for _ in $(seq 1 90); do
    grep -q "Started FraudGuardApplication" "$log" && break
    kill -0 "$servidor" 2>/dev/null || { cat "$log" >&2; echo "FALHA: a aplicação não subiu" >&2; exit 1; }
    sleep 1
done
grep -q "Started FraudGuardApplication" "$log" || { cat "$log" >&2; echo "FALHA: a aplicação não subiu em 90s" >&2; exit 1; }

expect() {
    local descricao="$1" obtido="$2" esperado="$3"
    if [[ "$obtido" == "$esperado" ]]; then
        echo "ok   $descricao"
    else
        echo "FALHA $descricao: esperado $esperado, veio $obtido" >&2
        exit 1
    fi
}

expect "liveness: UP" "$(curl -s -w ' %{http_code}' "$base/actuator/health/liveness")" '{"status":"UP"} 200'
expect "readiness: UP" "$(curl -s -w ' %{http_code}' "$base/actuator/health/readiness")" '{"status":"UP"} 200'
expect "env do actuator não exposto: 404" "$(curl -s -o /dev/null -w '%{http_code}' "$base/actuator/env")" 404

echo "fumaça HTTP: ok"
