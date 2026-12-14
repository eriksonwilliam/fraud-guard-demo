#!/usr/bin/env bash
# Fumaça do jar empacotado: sobe a aplicação de verdade e exercita o caminho
# principal. A sequência é:
#   - confere que o jar recusa subir sem senhas;
#   - sobe com senhas aleatórias desta execução;
#   - confere o health e o actuator fechado;
#   - confere o 401 sem credencial e o 403 de papel insuficiente;
#   - avalia uma transação fictícia MÉDIO, escala o caso e o conclui como admin;
#   - aplica e reverte contenção na conta;
#   - confere as métricas só para admin, o id de correlação e o log em JSON sem justificativa;
#   - confere o contrato em /docs.
# Uso: scripts/smoke-http.sh [caminho-do-jar]
set -euo pipefail

jar="${1:-$(ls target/fraud-guard-demo-*.jar | grep -v '\.original$' | head -n 1)}"
porta="${SMOKE_HTTP_PORT:-18080}"
base="http://127.0.0.1:$porta"
log="$(mktemp)"

expect() {
    local descricao="$1" obtido="$2" esperado="$3"
    if [[ "$obtido" == "$esperado" ]]; then
        echo "ok   $descricao"
    else
        echo "FALHA $descricao: esperado $esperado, veio $obtido" >&2
        exit 1
    fi
}

# Sem senha, a aplicação não sobe (ADR-005): falha na largada, com a variável que falta.
sem_senha="$(env -u FRAUDGUARD_SENHA_ANALISTA -u FRAUDGUARD_SENHA_REVISOR -u FRAUDGUARD_SENHA_ADMIN \
    timeout 120 java -jar "$jar" --server.port="$((porta + 1))" 2>&1 || true)"
expect "sem senha a aplicação não sobe" \
    "$(grep -o 'defina a variável FRAUDGUARD_SENHA_ANALISTA' <<<"$sem_senha" | head -n 1 || true)" \
    'defina a variável FRAUDGUARD_SENHA_ANALISTA'

# Senhas desta execução, nunca escritas em arquivo.
senha() { head -c 24 /dev/urandom | base64 | tr -d '/+=\n'; }
export FRAUDGUARD_SENHA_ANALISTA FRAUDGUARD_SENHA_REVISOR FRAUDGUARD_SENHA_ADMIN
FRAUDGUARD_SENHA_ANALISTA="$(senha)"
FRAUDGUARD_SENHA_REVISOR="$(senha)"
FRAUDGUARD_SENHA_ADMIN="$(senha)"
analista="analista-demo-01:$FRAUDGUARD_SENHA_ANALISTA"
revisor="revisor-demo-01:$FRAUDGUARD_SENHA_REVISOR"
admin="admin-demo-01:$FRAUDGUARD_SENHA_ADMIN"

java -jar "$jar" --server.port="$porta" >"$log" 2>&1 &
servidor=$!
trap 'kill "$servidor" 2>/dev/null || true; rm -f "$log"' EXIT

for _ in $(seq 1 90); do
    grep -q "Started FraudGuardApplication" "$log" && break
    kill -0 "$servidor" 2>/dev/null || { cat "$log" >&2; echo "FALHA: a aplicação não subiu" >&2; exit 1; }
    sleep 1
done
grep -q "Started FraudGuardApplication" "$log" || { cat "$log" >&2; echo "FALHA: a aplicação não subiu em 90s" >&2; exit 1; }

expect "liveness: UP" "$(curl -s -w ' %{http_code}' "$base/actuator/health/liveness")" '{"status":"UP"} 200'
expect "readiness: UP" "$(curl -s -w ' %{http_code}' "$base/actuator/health/readiness")" '{"status":"UP"} 200'
expect "env do actuator não exposto: 404" "$(curl -s -o /dev/null -w '%{http_code}' "$base/actuator/env")" 404

# Corpos só em ASCII: no Git Bash do Windows, argumento acentuado chega ao curl em outra codificação.
json='Content-Type: application/json'
transacao='{"id":"tx-fumaca-01","contaId":"conta-fumaca-01","valorEmCentavos":650000,"tipo":"PAGAMENTO","canal":"APLICATIVO","categoriaDoComerciante":"eletronicos","pais":"BR","ocorridaEm":"2026-03-10T14:30:00Z"}'
justificativa='{"justificativa":"conferido com o titular"}'
status() { curl -s -o /dev/null -w '%{http_code}' "$@"; }

expect "sem credencial: 401" "$(status "$base/casos")" 401
expect "senha errada: 401" "$(status -u "admin-demo-01:errada" "$base/casos")" 401

avaliacao="$(curl -s -w ' %{http_code}' -u "$analista" -X POST -H "$json" -d "$transacao" "$base/avaliacoes")"
expect "avaliação MÉDIO abre caso: 201" "$(grep -o '"faixa":"MEDIO".*"casoId":"caso-tx-fumaca-01","contaContida":false} 201' <<<"$avaliacao" | grep -o ' 201$' || true)" ' 201'
expect "caso na fila" "$(curl -s -u "$analista" "$base/casos" | grep -o '"id":"caso-tx-fumaca-01"' || true)" '"id":"caso-tx-fumaca-01"'
expect "analista não aprova: 403" "$(status -u "$analista" -X POST -H "$json" -d "$justificativa" "$base/casos/caso-tx-fumaca-01/aprovacao")" 403
expect "revisor escala: 200" "$(status -u "$revisor" -X POST -H "$json" -d "$justificativa" "$base/casos/caso-tx-fumaca-01/escalada")" 200
expect "revisor não conclui escalado: 403" "$(status -u "$revisor" -X POST -H "$json" -d "$justificativa" "$base/casos/caso-tx-fumaca-01/aprovacao")" 403
expect "admin conclui escalado: 200" "$(status -u "$admin" -X POST -H "$json" -d "$justificativa" "$base/casos/caso-tx-fumaca-01/aprovacao")" 200
expect "fila vazia depois de concluir" "$(curl -s -u "$analista" "$base/casos")" '[]'
expect "aprovar de novo: 409" "$(status -u "$admin" -X POST -H "$json" -d "$justificativa" "$base/casos/caso-tx-fumaca-01/aprovacao")" 409
expect "caso inexistente: 404" "$(status -u "$analista" "$base/casos/caso-nenhum")" 404

expect "revisor não contém conta: 403" "$(status -u "$revisor" -X POST -H "$json" -d "$justificativa" "$base/contas/conta-fumaca-01/contencao")" 403
expect "admin contém conta: 201" "$(status -u "$admin" -X POST -H "$json" -d "$justificativa" "$base/contas/conta-fumaca-01/contencao")" 201
expect "avaliação de conta contida" "$(curl -s -u "$analista" -X POST -H "$json" -d "${transacao/tx-fumaca-01/tx-fumaca-02}" "$base/avaliacoes" | grep -o '"contaContida":true' || true)" '"contaContida":true'
expect "admin reverte contenção: 200" "$(status -u "$admin" -X POST -H "$json" -d "$justificativa" "$base/contas/conta-fumaca-01/contencao/reversao")" 200
expect "auditoria da contenção" "$(curl -s -u "$admin" "$base/contencoes" | grep -o '"acao":"[A-Z]*"' | tr '\n' ' ')" '"acao":"APLICAR" "acao":"REVERTER" '

# Observabilidade (ADR-006).
expect "métricas sem credencial: 401" "$(status "$base/actuator/metrics")" 401
expect "métricas para analista: 403" "$(status -u "$analista" "$base/actuator/metrics")" 403
expect "decisões contadas nas métricas" "$(curl -s -u "$admin" "$base/actuator/metrics/fraudguard.decisoes" | grep -o '"statistic":"COUNT","value":2.0' || true)" '"statistic":"COUNT","value":2.0'
expect "id de correlação devolvido" "$(curl -s -o /dev/null -D - -u "$analista" -H 'X-Request-Id: fumaca-req-01' "$base/casos" | tr -d '\r' | grep -i '^x-request-id:' || true)" 'X-Request-Id: fumaca-req-01'
expect "log JSON com a avaliação correlacionada" "$(grep '"evento":"transacao_avaliada"' "$log" | grep -c '"requestId":"' || true)" 2
expect "log sem justificativa" "$(grep -c 'conferido com o titular' "$log" || true)" 0

expect "Swagger UI em /docs sem credencial: 200" "$(status -L "$base/docs")" 200
expect "contrato em /docs/openapi.json" "$(curl -s "$base/docs/openapi.json" | grep -o '"/contas/{contaId}/contencao"' || true)" '"/contas/{contaId}/contencao"'

echo "fumaça HTTP: ok"
