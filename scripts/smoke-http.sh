#!/usr/bin/env bash
# Fumaça do jar empacotado: sobe a aplicação de verdade, confere que liveness e
# readiness respondem UP, que endpoints sensíveis do actuator não estão
# expostos e exercita o caminho principal da API: avaliar uma transação
# fictícia MÉDIO, achar o caso na fila, aprovar, receber 409 ao repetir, e o
# contrato em /docs. Uso: scripts/smoke-http.sh [caminho-do-jar]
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

json='Content-Type: application/json'
transacao='{"id":"tx-fumaca-01","contaId":"conta-fumaca-01","valorEmCentavos":650000,"tipo":"PAGAMENTO","canal":"APLICATIVO","categoriaDoComerciante":"eletronicos","pais":"BR","ocorridaEm":"2026-03-10T14:30:00Z"}'
# Corpos só em ASCII: no Git Bash do Windows, argumento acentuado chega ao curl em outra codificação.
revisao='{"revisor":"revisor-demo-01","justificativa":"titular confirmou a compra"}'

avaliacao="$(curl -s -w ' %{http_code}' -X POST -H "$json" -d "$transacao" "$base/avaliacoes")"
expect "avaliação MÉDIO abre caso: 201" "$(grep -o '"faixa":"MEDIO".*"casoId":"caso-tx-fumaca-01"} 201' <<<"$avaliacao" | grep -o ' 201$' || true)" ' 201'
expect "caso na fila" "$(curl -s "$base/casos" | grep -o '"id":"caso-tx-fumaca-01"' || true)" '"id":"caso-tx-fumaca-01"'
expect "aprovação: 200" "$(curl -s -o /dev/null -w '%{http_code}' -X POST -H "$json" -d "$revisao" "$base/casos/caso-tx-fumaca-01/aprovacao")" 200
expect "fila vazia depois de aprovar" "$(curl -s "$base/casos")" '[]'
expect "aprovar de novo: 409" "$(curl -s -o /dev/null -w '%{http_code}' -X POST -H "$json" -d "$revisao" "$base/casos/caso-tx-fumaca-01/aprovacao")" 409
expect "caso inexistente: 404" "$(curl -s -o /dev/null -w '%{http_code}' "$base/casos/caso-nenhum")" 404
expect "Swagger UI em /docs: 200" "$(curl -s -L -o /dev/null -w '%{http_code}' "$base/docs")" 200
expect "contrato em /docs/openapi.json" "$(curl -s "$base/docs/openapi.json" | grep -o '"/casos/{casoId}/aprovacao"' || true)" '"/casos/{casoId}/aprovacao"'

echo "fumaça HTTP: ok"
