# fraud-guard-demo

Antifraude demonstrativo em Java e Spring Boot. Ele avalia transações com
regras explicáveis e calcula um score com motivos. Os casos duvidosos vão para
revisão humana, e há contenção simulada de conta. Nenhum dado é real.

> **Projeto demonstrativo.**
>
> - **Dados:** todos os dados são fictícios, gerados localmente. Não envie
>   dado real de pessoa, conta ou transação.
> - **Contenção:** é simulada e não chega a nenhum sistema.
> - **Produção:** não use em produção. Os dados ficam só em memória, há um
>   usuário fixo por papel e não há TLS. Por isso a aplicação escuta só em
>   `127.0.0.1`.

## Visão geral

A demonstração segue quatro ideias, a tese do
[ADR-000](docs/adr/000-tese-e-stack.md):

1. **Regras explicáveis:** cinco regras determinísticas e versionadas. O mesmo
   insumo dá sempre o mesmo resultado.
2. **Score com motivos:** cada regra acionada soma o seu peso a um score de 0
   a 100, que vem com uma explicação legível.
3. **Revisão humana na zona de dúvida:** risco MÉDIO ou ALTO abre um caso
   numa fila. Uma pessoa aprova, recusa ou escala, sempre com justificativa, e
   tudo fica numa trilha de auditoria.
4. **Contenção autorizada, auditada e reversível:** um admin bloqueia uma
   conta fictícia (simulação) e pode desfazer.

```mermaid
flowchart LR
    T[Transação fictícia] --> A[Motor de regras]
    A --> S[Score com motivos]
    S -- BAIXO --> F[Decisão registrada]
    S -- MÉDIO ou ALTO --> C[Caso na fila de revisão]
    C -- revisor --> AP[Aprovado]
    C -- revisor --> RE[Recusado]
    C -- revisor --> ES[Escalado]
    ES -- só admin --> AP
    ES -- só admin --> RE
    ADM[Admin] -. contém / reverte .-> K[Contenção da conta]
    K -. contaContida: true .-> F
```

Tudo é exposto por uma API HTTP, com o contrato OpenAPI em `/docs`, HTTP Basic
com papéis, limite de taxa, log em JSON e métricas.

## Guia rápido

Requisitos:

- JDK 25 em `JAVA_HOME`;
- `bash`, `curl` e `git`. No Windows, use o Git Bash.

O Maven vem pelo wrapper, sem instalação.

### 1. Subir a aplicação

```bash
git clone https://github.com/eriksonwilliam/fraud-guard-demo.git
cd fraud-guard-demo

# Senhas dos três usuários de demonstração, só nesta sessão do terminal.
# Mínimo de 12 caracteres; sem elas, a aplicação não sobe.
export FRAUDGUARD_SENHA_ANALISTA="$(head -c 24 /dev/urandom | base64 | tr -d '/+=')"
export FRAUDGUARD_SENHA_REVISOR="$(head -c 24 /dev/urandom | base64 | tr -d '/+=')"
export FRAUDGUARD_SENHA_ADMIN="$(head -c 24 /dev/urandom | base64 | tr -d '/+=')"

./mvnw -q -DskipTests package
java -jar target/fraud-guard-demo-1.0.0.jar > /tmp/fraud-guard-demo.log 2>&1 &
until curl -sf http://127.0.0.1:8080/actuator/health/readiness; do sleep 2; done
# {"status":"UP"}
```

O Swagger UI fica em http://127.0.0.1:8080/docs. O botão Authorize pede o
usuário e a senha do HTTP Basic.

### 2. Percorrer os cenários

Os comandos abaixo continuam no mesmo terminal, para reaproveitar as senhas.
Os corpos estão só em ASCII porque, no Git Bash, um argumento acentuado chega
ao `curl` em outra codificação.

```bash
B=http://127.0.0.1:8080
ANALISTA="analista-demo-01:$FRAUDGUARD_SENHA_ANALISTA"
REVISOR="revisor-demo-01:$FRAUDGUARD_SENHA_REVISOR"
ADMIN="admin-demo-01:$FRAUDGUARD_SENHA_ADMIN"
J='Content-Type: application/json'
transacao() {  # id, conta, valor em centavos
  echo "{\"id\":\"$1\",\"contaId\":\"$2\",\"valorEmCentavos\":$3,\"tipo\":\"PAGAMENTO\",\"canal\":\"APLICATIVO\",\"categoriaDoComerciante\":\"eletronicos\",\"pais\":\"BR\",\"ocorridaEm\":\"2026-03-10T14:30:00Z\"}"
}

# Risco baixo: nenhuma regra aciona e nenhum caso é aberto.
curl -s -u "$ANALISTA" -X POST $B/avaliacoes -H "$J" -d "$(transacao tx-exemplo-00 conta-exemplo-00 12000)"
# {"decisao":{..."score":0,"faixa":"BAIXO","explicacao":"Risco BAIXO (0/100). Nenhuma regra acionada."...},"casoId":null,"contaContida":false}

# Aprovar: R$ 6.500,00 aciona R01, o score dá 35 (MÉDIO) e abre um caso.
curl -s -u "$ANALISTA" -X POST $B/avaliacoes -H "$J" -d "$(transacao tx-exemplo-01 conta-exemplo-01 650000)"
# {"decisao":{..."score":35,"faixa":"MEDIO","explicacao":"Risco MÉDIO (35/100). Principais motivos: Valor acima do limite (+35)."...},"casoId":"caso-tx-exemplo-01",...}
curl -s -u "$ANALISTA" $B/casos
curl -s -u "$REVISOR" -X POST $B/casos/caso-tx-exemplo-01/aprovacao -H "$J" \
  -d '{"justificativa":"titular confirmou a compra"}'
# 200; repetir dá 409, porque o caso já está APROVADO.

# Revisar com escalada: o revisor escala, não pode concluir, e o admin conclui.
curl -s -u "$ANALISTA" -X POST $B/avaliacoes -H "$J" -d "$(transacao tx-exemplo-02 conta-exemplo-02 650000)"
curl -s -u "$REVISOR" -X POST $B/casos/caso-tx-exemplo-02/escalada -H "$J" \
  -d '{"justificativa":"padrao novo, quero segunda opiniao"}'
curl -s -u "$REVISOR" -X POST $B/casos/caso-tx-exemplo-02/aprovacao -H "$J" -d '{"justificativa":"ok"}'
# {"detail":"caso caso-tx-exemplo-02 está ESCALADO e só ADMIN o conclui","status":403,"title":"Sem permissão"}
curl -s -u "$ADMIN" -X POST $B/casos/caso-tx-exemplo-02/recusa -H "$J" \
  -d '{"justificativa":"fraude confirmada na segunda analise"}'
# 200, "estado":"RECUSADO", trilha: sistema, revisor-demo-01, admin-demo-01

# Conter: a conta fica marcada nas próximas avaliações, sem mudar o score.
curl -s -u "$ADMIN" -X POST $B/contas/conta-exemplo-01/contencao -H "$J" -d '{"justificativa":"rajada suspeita"}'
# 201, "ativa":true
curl -s -u "$ANALISTA" -X POST $B/avaliacoes -H "$J" -d "$(transacao tx-exemplo-03 conta-exemplo-01 12000)"
# ..."contaContida":true
curl -s -u "$ADMIN" -X POST $B/contas/conta-exemplo-01/contencao/reversao -H "$J" \
  -d '{"justificativa":"titular confirmou as compras"}'
curl -s -u "$ADMIN" $B/contencoes
# trilha: APLICAR e REVERTER, com autor, papel, justificativa e instante

# Acompanhar: métricas só para admin, e o 401 sem credencial.
curl -s -u "$ADMIN" "$B/actuator/metrics/fraudguard.decisoes?tag=faixa:MEDIO"
# {..."measurements":[{"statistic":"COUNT","value":2.0}],"name":"fraudguard.decisoes"}
curl -s $B/casos
# {"detail":"credenciais ausentes ou inválidas","status":401,"title":"Não autenticado"}
```

O log da aplicação sai em JSON, uma linha por evento, e nunca traz valor,
justificativa nem senha:

```bash
grep '"evento"' /tmp/fraud-guard-demo.log
kill %1   # encerra a aplicação
```

Os dados ficam em memória e somem ao encerrar.

## Arquitetura

A arquitetura é hexagonal (ports & adapters), num monólito só:

- **`domain`:** as regras de negócio puras, sem framework e sem I/O.
- **`application`:** os casos de uso e as portas (relógio, gerador de id,
  repositórios, telemetria).
- **`infrastructure`:** os adapters (HTTP, segurança, memória, arquivos
  versionados, log e métricas).

O `FronteiraDeCamadasTest` quebra o build se a direção das dependências for
violada. O teste confere também os contextos:

- a avaliação não conhece a revisão;
- avaliação, score e revisão não conhecem a contenção;
- a borda HTTP não fala com outros adapters.

| ADR | Decisão |
| --- | --- |
| [000](docs/adr/000-tese-e-stack.md) | Tese do projeto, stack e estrutura |
| [001](docs/adr/001-motor-de-regras.md) | Motor de regras e conjunto versionado |
| [002](docs/adr/002-score-explicavel.md) | Score por soma de pesos, faixas e explicação |
| [003](docs/adr/003-fila-de-revisao-humana.md) | Fila de revisão, estados, trilha e concorrência |
| [004](docs/adr/004-api-http.md) | API HTTP, ProblemDetail e OpenAPI |
| [005](docs/adr/005-seguranca-e-contencao.md) | Papéis, contenção simulada e limite de taxa |
| [006](docs/adr/006-observabilidade.md) | Log estruturado, métricas e correlação |

## Regras (conjunto v1)

| Id | Aciona quando |
| --- | --- |
| `R01-valor-acima-do-limite` | valor acima de R$ 5.000,00 |
| `R02-velocidade` | mais de 5 transações da conta em 10 minutos |
| `R03-horario-atipico` | entre 04h e 08h UTC (01h–05h em Brasília) |
| `R04-pais-fora-do-habitual` | país em que a conta nunca transacionou |
| `R05-categoria-de-risco` | comerciante de apostas, criptoativos ou joias |

Os parâmetros ficam em
[`regras/conjunto-v1.json`](src/main/resources/regras/conjunto-v1.json). Uma
versão publicada não muda: alterar uma regra é publicar a v2, e um teste
confere o SHA-256 de cada versão publicada (ADR-001).

## Score (modelo v1)

O score é a soma dos pesos das regras acionadas. Os pesos somam 100, então a
soma das contribuições é exatamente o score, sem teto e sem ponto flutuante.

| Regra | Peso |
| --- | --- |
| R01 valor acima do limite | 35 |
| R02 velocidade | 25 |
| R04 país fora do habitual | 20 |
| R03 horário atípico | 10 |
| R05 categoria de risco | 10 |

| Faixa | Score | Efeito |
| --- | --- | --- |
| BAIXO | 0 a 29 | decisão registrada, sem caso |
| MÉDIO | 30 a 59 | abre caso de revisão |
| ALTO | 60 a 100 | abre caso de revisão |

Pesos e faixas ficam em
[`score/modelo-v1.json`](src/main/resources/score/modelo-v1.json), versionado
e imutável como as regras. Exemplo de explicação:

```
Risco ALTO (75/100). Principais motivos: Valor acima do limite (+35),
País fora do habitual da conta (+20), Horário atípico (+10). Mais 1 motivo somando +10.
```

## Revisão humana

Toda decisão MÉDIO ou ALTO abre um caso `caso-<transação>`; BAIXO não abre.
Reavaliar a mesma transação não abre outro caso: o caso revisa a decisão que
o abriu.

| Estado | Aprovar | Recusar | Escalar |
| --- | --- | --- | --- |
| PENDENTE | APROVADO (revisor) | RECUSADO (revisor) | ESCALADO (revisor) |
| ESCALADO | APROVADO (só admin) | RECUSADO (só admin) | 409 |
| APROVADO, RECUSADO | 409 | 409 | 409 |

- **Justificativa:** toda ação exige uma justificativa não vazia, e quem age
  vem da credencial.
- **Concorrência:** revisões simultâneas do mesmo caso produzem uma transição
  só, e as outras recebem 409 sem gravar nada. Aberturas simultâneas guardam
  um caso só.
- **Fila:** mostra PENDENTE e ESCALADO, nesta ordem:
  1. escalados primeiro;
  2. maior score;
  3. o mais antigo;
  4. id, para desempatar.
- **Trilha:** guarda ação, autor, justificativa, instante e estado
  resultante, e só cresce. Caso concluído sai da fila e continua consultável.

## Contenção

A contenção é um bloqueio **simulado** de conta fictícia.

- **Quem age:** só admin aplica ou reverte, sempre com justificativa.
- **Conflitos:** aplicar numa conta já contida, ou reverter uma conta livre,
  dá 409. Reverter uma conta que nunca foi contida dá 404.
- **Efeito:** as avaliações da conta saem com `contaContida: true`. O score não
  muda, para não misturar a decisão humana com o sinal de risco.
- **Auditoria:** a trilha guarda autor, papel, justificativa e instante, só
  cresce, e é consultada em `GET /contencoes`.

## API HTTP e segurança

O contrato completo está em `/docs` (Swagger UI) e em `/docs/openapi.json`.

| Método e rota | O que faz | Papel mínimo |
| --- | --- | --- |
| `POST /avaliacoes` | avalia uma transação fictícia; MÉDIO e ALTO devolvem o `casoId` | analista |
| `GET /casos` | fila de revisão, em ordem de prioridade | analista |
| `GET /casos/{casoId}` | decisão e trilha completa do caso | analista |
| `POST /casos/{casoId}/aprovacao` | aprova | revisor (caso ESCALADO: admin) |
| `POST /casos/{casoId}/recusa` | recusa | revisor (caso ESCALADO: admin) |
| `POST /casos/{casoId}/escalada` | escala para o topo da fila | revisor |
| `POST /contas/{contaId}/contencao` | aplica contenção simulada | admin |
| `POST /contas/{contaId}/contencao/reversao` | reverte a contenção | admin |
| `GET /contencoes` | auditoria da contenção | admin |
| `GET /actuator/metrics/**` | métricas | admin |
| `GET /actuator/health/**`, `/docs` | health e contrato | nenhum |

- **Papéis:** cada papel inclui o anterior. Há um usuário fictício por papel:
  `analista-demo-01`, `revisor-demo-01` e `admin-demo-01`.
- **Senhas:** vêm só de `FRAUDGUARD_SENHA_ANALISTA`, `FRAUDGUARD_SENHA_REVISOR`
  e `FRAUDGUARD_SENHA_ADMIN`, e na memória fica só o hash bcrypt.
- **Limite de taxa:** é por IP e roda antes da autenticação, com rajada de 120
  requisições, repostas a 120 por minuto. O health fica de fora.
- **Erros:** todo erro sai em `application/problem+json` (RFC 9457):

  | Status | Quando |
  | --- | --- |
  | 400 | entrada inválida, inclusive campo desconhecido e texto acima do limite (id até 64 caracteres, justificativa até 500) |
  | 401 | credencial ausente ou inválida, sem dizer se o usuário existe |
  | 403 | o papel não permite a operação |
  | 404 | caso inexistente, ou conta que nunca foi contida |
  | 409 | a ação não cabe no estado atual, ou outra ação gravou antes |
  | 429 | limite de taxa excedido, com `Retry-After` |
  | 500 | erro inesperado, com corpo genérico e o detalhe só no log |

- **Formatos:** dinheiro vai em centavos (inteiro) e instantes em ISO-8601 UTC.

## Observabilidade

Os casos de uso avisam a porta `Telemetria` só depois que o fato está gravado.
O adapter transforma cada aviso numa linha de log e num contador.

- **Log:** sai em JSON (ECS), com o campo `evento`, que pode ser
  `transacao_avaliada`, `caso_aberto`, `caso_revisado`, `contencao_alterada`
  ou `requisicao_recusada`.
  - **Leva:** só ids fictícios, versões, enums e o usuário de demonstração.
  - **Nunca leva:** valor, justificativa, explicação nem credencial.
- **Correlação:** toda requisição tem um id, o `X-Request-Id` recebido (até
  64 caracteres de `[A-Za-z0-9._-]`) ou um UUID gerado. Ele aparece em toda
  linha de log da requisição e volta no cabeçalho da resposta, inclusive em
  respostas de erro.
- **Métricas:** ficam em `/actuator/metrics`, só para admin.

  | Métrica | Etiquetas |
  | --- | --- |
  | `fraudguard.decisoes` | `resultado`, `faixa` |
  | `fraudguard.avaliacao.duracao` | — |
  | `fraudguard.regras.acionadas` | `regra` |
  | `fraudguard.casos.abertos` | `faixa` |
  | `fraudguard.casos.revisoes` | `acao`, `estado` |
  | `fraudguard.contencoes` | `acao` |
  | `fraudguard.requisicoes.recusadas` | `motivo` (`NAO_AUTENTICADO`, `SEM_PERMISSAO`, `LIMITE_EXCEDIDO`) |

- **Health:** liveness e readiness ficam em `/actuator/health/liveness` e
  `/actuator/health/readiness`, sem detalhes.

Tracing distribuído não entra. Num monólito sem chamada a outro serviço, o id
de correlação no log mostra o mesmo; o ADR-006 descreve como migrar para
OpenTelemetry.

## Casos de demonstração

Os casos fictícios de
[`CasosDeDemonstracao`](src/main/java/dev/eriksonwilliam/fraudguard/infrastructure/sintetico/CasosDeDemonstracao.java)
têm o resultado fixado em teste:

| Caso | Regras acionadas | Score | Faixa |
| --- | --- | --- | --- |
| `compra-comum` | nenhuma | 0 | BAIXO |
| `valor-alto` | R01 | 35 | MÉDIO |
| `rajada` | R02 | 25 | BAIXO |
| `madrugada` | R03 | 10 | BAIXO |
| `pais-novo` | R04 | 20 | BAIXO |
| `categoria-de-risco` | R05 | 10 | BAIXO |
| `varios-motivos` | R01, R03, R04, R05 | 75 | ALTO |
| `primeira-transacao-no-exterior` | nenhuma (sem histórico, não há hábito para comparar) | 0 | BAIXO |
| `pais-novo-de-madrugada` | R03, R04 | 30 | MÉDIO (limite exato) |

Para volume, o `GeradorDeMassaSintetica` gera transações com semente fixa: a
mesma semente produz a mesma massa em qualquer JVM.

## Fases

| Fase | Issue | PR | Conteúdo |
| --- | --- | --- | --- |
| 0 | #1 | #8 | Esqueleto do projeto e ADR-000 |
| 1 | #2 | #9 | Domínio fictício e motor de regras |
| 2 | #3 | #10 | Score de risco explicável |
| 3 | #4 | #11 | Fila de revisão humana |
| 3b | #12 | #13 | API HTTP com OpenAPI |
| 4 | #5 | #14 | Segurança e contenção |
| 5 | #6 | #15 | Observabilidade e testes |
| 6 | #7 | #16 | README final e release v1.0.0 |

As notas da release estão em
[`docs/release-notes/v1.0.0.md`](docs/release-notes/v1.0.0.md).

## Como verificar

```bash
scripts/verificar.sh
```

O script roda o mesmo que a CI: build limpo, testes, gate de 100% de cobertura
(linha e branch) e uma fumaça HTTP sobre o jar empacotado.

A fumaça confere:

- que o jar não sobe sem senha e sobe com senhas aleatórias;
- o 401 e o 403;
- o fluxo de revisão com um caso escalado concluído por admin;
- o ciclo da contenção;
- as métricas, só para admin;
- o id de correlação e o log sem justificativa;
- o `/docs`.

Os testes geram senhas aleatórias a cada execução. Entre eles estão:

- **Regras e score:**
  - cada regra no limite exato, logo abaixo e logo acima;
  - cada limite de faixa;
  - determinismo com ordem embaralhada;
  - propriedades sobre mil transações sintéticas (a soma das contribuições é
    o score, e score zero equivale a nenhum alerta).
- **Versões publicadas:** regras e modelo imutáveis, conferidos por SHA-256.
- **Revisão:**
  - cada transição, as permitidas e as em conflito;
  - a ordem da fila, testada com embaralhamento;
  - abertura e revisões simultâneas, com intercalação determinística e com
    threads reais.
- **HTTP real:**
  - a matriz rota × papel inteira;
  - cada status de erro em ProblemDetail;
  - a contenção simultânea (um 201 e o resto 409);
  - o 429 com `Retry-After`.
- **Observabilidade:**
  - aviso só do fato gravado;
  - campos do log e etiquetas das métricas;
  - o id de correlação aceito, recusado ou gerado;
  - os cenários críticos acompanhados pelas métricas e pelo log, sem
    justificativa, valor nem senha.
- **Fronteiras e dados:**
  - a direção das dependências entre camadas e contextos;
  - a varredura de todo arquivo versionável atrás de dado real ou segredo.

## Estrutura

```
src/main/java/dev/eriksonwilliam/fraudguard
├── domain/              transação, histórico e validação, sem framework e sem I/O
│   ├── regras/          as cinco regras, conjunto versionado, motor e avaliação
│   ├── score/           modelo de score, faixas, contribuições e calculadora
│   ├── decisao/         decisão (avaliação + score) e o evento TransacaoAvaliada
│   ├── revisao/         caso, estados, trilha de revisão e ordem da fila
│   └── contencao/       contenção simulada de conta e a trilha de auditoria
├── application/         casos de uso e portas (relógio, id, repositórios, telemetria)
└── infrastructure/
    ├── http/            API HTTP, erros em ProblemDetail e cabeçalho do OpenAPI
    ├── seguranca/       HTTP Basic, papéis, usuários da demonstração e limite de taxa
    ├── observabilidade/ log estruturado, métricas Micrometer e id de correlação
    ├── json/            leitura dos arquivos versionados
    ├── regras/          leitor do conjunto de regras
    ├── score/           leitor do modelo de score
    ├── memoria/         histórico, decisões, casos e contenções em memória
    ├── eventos/         publicação de TransacaoAvaliada e encaminhamento à revisão
    ├── tempo/           relógio do sistema (UTC)
    └── sintetico/       massa sintética e casos de demonstração
src/main/resources/regras/   conjuntos de regras publicados
src/main/resources/score/    modelos de score publicados
docs/adr/                    decisões de arquitetura
docs/release-notes/          notas de cada release
scripts/                     verificação local e fumaça
```

## Stack

- Java 25 (Temurin)
- Spring Boot 4.2.0 (WebMVC, Actuator e log estruturado ECS)
- Spring Security 7.2 (HTTP Basic e papéis)
- Micrometer (métricas, via Actuator)
- springdoc-openapi 3.3.0 (contrato e Swagger UI em `/docs`)
- Maven 3.9.16 via wrapper
- JaCoCo 0.8.16, com gate de 100% de linha e branch

## Contribuição

Veja o [CONTRIBUTING](CONTRIBUTING.md).

## Licença

[MIT](LICENSE) — Erikson William.
