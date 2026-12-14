# fraud-guard-demo

Antifraude demonstrativo em Java e Spring Boot: regras explicáveis, score com
motivos, revisão humana e contenção, sem dado real.

A tese, a stack e as alternativas descartadas estão no
[ADR-000](docs/adr/000-tese-e-stack.md). O motor de regras está no
[ADR-001](docs/adr/001-motor-de-regras.md), o score no
[ADR-002](docs/adr/002-score-explicavel.md), a revisão humana no
[ADR-003](docs/adr/003-fila-de-revisao-humana.md), a API HTTP no
[ADR-004](docs/adr/004-api-http.md), a segurança e a contenção no
[ADR-005](docs/adr/005-seguranca-e-contencao.md) e a observabilidade no
[ADR-006](docs/adr/006-observabilidade.md).

## Estado

**Fase 5 — observabilidade e testes.** Uma transação fictícia é avaliada
contra as regras em vigor e o histórico da conta. Cada regra acionada soma o
seu peso a um score de 0 a 100, classificado em faixa de risco e acompanhado
de uma explicação legível. Decisões de risco MÉDIO ou ALTO abrem um caso numa
fila de revisão, onde uma pessoa aprova, recusa ou escala, sempre com
justificativa. Cada ação fica numa trilha de auditoria que só cresce. Tudo isso
está exposto por HTTP, com o contrato OpenAPI em `/docs`, atrás de HTTP Basic,
com papéis e limite de taxa. Um admin pode conter uma conta fictícia (bloqueio
simulado, reversível e auditado). Cada decisão, revisão, contenção e recusa
vira uma linha de log em JSON e um contador. O log não leva valor,
justificativa nem credencial, e cada requisição tem um id de correlação.

| Fase | Issue | Conteúdo |
| --- | --- | --- |
| 0 | #1 | Esqueleto do projeto e ADR-000 |
| 1 | #2 | Domínio fictício e motor de regras |
| 2 | #3 | Score de risco explicável |
| 3 | #4 | Fila de revisão humana |
| 3b | #12 | API HTTP com OpenAPI |
| 4 | #5 | Segurança e contenção |
| 5 | #6 | Observabilidade e testes |
| 6 | #7 | README final e release |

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
versão publicada não muda: alterar uma regra é publicar a v2 (ver ADR-001).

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

| Faixa | Score |
| --- | --- |
| BAIXO | 0 a 29 |
| MÉDIO | 30 a 59 |
| ALTO | 60 a 100 |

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
| PENDENTE | APROVADO | RECUSADO | ESCALADO |
| ESCALADO | APROVADO | RECUSADO | conflito |
| APROVADO, RECUSADO | conflito | conflito | conflito |

- Toda ação exige revisor e justificativa não vazia.
- Ação fora da tabela é `ErroDeConflito`, e caso inexistente é
  `NaoEncontrado`. Na borda HTTP, serão 409 e 404.
- Revisões simultâneas do mesmo caso produzem uma transição só. A que perde a
  corrida é `ErroDeConflito` e não grava nada. Aberturas simultâneas guardam
  um caso só.
- Reavaliar uma transação cujo caso já está APROVADO ou RECUSADO devolve o
  caso como está, sem reabrir.
- A fila mostra os casos PENDENTE e ESCALADO, nesta ordem:
  1. escalados primeiro;
  2. maior score;
  3. o mais antigo;
  4. id, para desempatar.
- Caso concluído sai da fila e continua consultável, com a trilha completa.
- Cada registro da trilha guarda a ação, o autor, a justificativa, o instante
  (lido de um relógio injetado) e o estado resultante.

## API HTTP

O contrato completo está em `/docs` (Swagger UI) e em `/docs/openapi.json`.

| Método e rota | O que faz | Status |
| --- | --- | --- |
| Método e rota | O que faz | Papel mínimo |
| --- | --- | --- |
| `POST /avaliacoes` | avalia uma transação fictícia; MÉDIO e ALTO devolvem o `casoId` aberto | analista |
| `GET /casos` | fila de revisão, em ordem de prioridade | analista |
| `GET /casos/{casoId}` | decisão e trilha completa do caso | analista |
| `POST /casos/{casoId}/aprovacao` | aprova | revisor (caso ESCALADO: admin) |
| `POST /casos/{casoId}/recusa` | recusa | revisor (caso ESCALADO: admin) |
| `POST /casos/{casoId}/escalada` | escala para o topo da fila | revisor |
| `POST /contas/{contaId}/contencao` | aplica contenção simulada na conta | admin |
| `POST /contas/{contaId}/contencao/reversao` | reverte a contenção | admin |
| `GET /contencoes` | auditoria da contenção | admin |

Cada papel inclui o anterior: o revisor faz tudo que o analista faz, e o admin
tudo que o revisor faz. `/docs` e o health do actuator não exigem credencial.

Todo erro sai em `application/problem+json` (RFC 9457):

- **400:** entrada inválida, inclusive campo desconhecido e texto acima do
  limite (ids até 64 caracteres, justificativa até 500);
- **401:** credencial ausente ou inválida, sem dizer se o usuário existe;
- **403:** o papel não permite a operação;
- **404:** caso inexistente, ou conta que nunca foi contida;
- **409:** a ação não cabe no estado atual, ou outra ação gravou antes;
- **429:** limite de taxa excedido, com `Retry-After`;
- **500:** erro inesperado, com corpo genérico e o detalhe só no log.

### Papéis e usuários

A demonstração tem um usuário fictício por papel: `analista-demo-01`,
`revisor-demo-01` e `admin-demo-01`. As senhas vêm só das variáveis de ambiente
`FRAUDGUARD_SENHA_ANALISTA`, `FRAUDGUARD_SENHA_REVISOR` e
`FRAUDGUARD_SENHA_ADMIN`. Nunca ficam no repositório, e na memória só existe o
hash. Sem elas, ou com menos de 12 caracteres, a aplicação não sobe.

Quem revisa ou contém é quem está autenticado: o nome vai para a trilha de
auditoria, e não há campo de revisor no corpo.

### Contenção

A contenção é um bloqueio **simulado** de conta fictícia: não chega a nenhum
sistema real.

- **Efeito:** com a contenção ativa, as avaliações da conta saem com
  `contaContida: true`. O score não muda.
- **Ciclo de vida:** só admin aplica ou reverte, sempre com justificativa.
  Aplicar numa conta já contida, ou reverter uma conta livre, é 409.
- **Auditoria:** cada ação guarda autor, papel, justificativa e instante, numa
  trilha que só cresce.

### Limite de taxa

O limite é por IP, antes da autenticação, para frear também tentativa de senha
por força bruta. A rajada é de até 120 requisições, repostas a 120 por minuto
(`fraudguard.seguranca.limite-de-taxa`). O health do actuator fica de fora.

```bash
curl -s -u "analista-demo-01:$FRAUDGUARD_SENHA_ANALISTA" -X POST http://127.0.0.1:8080/avaliacoes \
  -H 'Content-Type: application/json' -d '{
  "id": "tx-exemplo-01", "contaId": "conta-exemplo-01", "valorEmCentavos": 650000,
  "tipo": "PAGAMENTO", "canal": "APLICATIVO", "categoriaDoComerciante": "eletronicos",
  "pais": "BR", "ocorridaEm": "2026-03-10T14:30:00Z"}'
# 201: score 35, faixa MEDIO, "casoId": "caso-tx-exemplo-01"

curl -s -u "analista-demo-01:$FRAUDGUARD_SENHA_ANALISTA" http://127.0.0.1:8080/casos
curl -s -u "revisor-demo-01:$FRAUDGUARD_SENHA_REVISOR" -X POST \
  http://127.0.0.1:8080/casos/caso-tx-exemplo-01/aprovacao \
  -H 'Content-Type: application/json' -d '{"justificativa": "titular confirmou a compra"}'
# 200 na primeira vez; 409 se repetir

curl -s -u "admin-demo-01:$FRAUDGUARD_SENHA_ADMIN" -X POST \
  http://127.0.0.1:8080/contas/conta-exemplo-01/contencao \
  -H 'Content-Type: application/json' -d '{"justificativa": "rajada suspeita"}'
# 201; a próxima avaliação da conta sai com "contaContida": true
```

Dinheiro vai em centavos e instantes em ISO-8601 UTC.

## Observabilidade

Os casos de uso avisam a porta `Telemetria` depois que o fato está gravado.
O adapter transforma cada aviso numa linha de log e num contador
([ADR-006](docs/adr/006-observabilidade.md)).

- **Log:** sai em JSON (ECS), uma linha por evento, com o campo `evento`
  (`transacao_avaliada`, `caso_aberto`, `caso_revisado`, `contencao_alterada`,
  `requisicao_recusada`). Ele leva só ids fictícios, versões, enums e o nome
  do usuário de demonstração; valor, justificativa, explicação e credencial
  nunca entram.
- **Correlação:** toda requisição tem um id, o `X-Request-Id` recebido (até
  64 caracteres de `[A-Za-z0-9._-]`) ou um UUID gerado. Ele aparece em toda
  linha de log da requisição e volta no cabeçalho da resposta, inclusive em
  respostas de erro.
- **Métricas:** ficam em `/actuator/metrics`, só para ADMIN:

  | Métrica | Etiquetas |
  | --- | --- |
  | `fraudguard.decisoes` | `resultado`, `faixa` |
  | `fraudguard.avaliacao.duracao` | — |
  | `fraudguard.regras.acionadas` | `regra` |
  | `fraudguard.casos.abertos` | `faixa` |
  | `fraudguard.casos.revisoes` | `acao`, `estado` |
  | `fraudguard.contencoes` | `acao` |
  | `fraudguard.requisicoes.recusadas` | `motivo` (`NAO_AUTENTICADO`, `SEM_PERMISSAO`, `LIMITE_EXCEDIDO`) |

- **Health:** `/actuator/health/liveness` e `/readiness` continuam abertos e
  sem detalhes.

```bash
curl -s -u "admin-demo-01:$FRAUDGUARD_SENHA_ADMIN" \
  'http://127.0.0.1:8080/actuator/metrics/fraudguard.decisoes?tag=faixa:MEDIO'
# {"name":"fraudguard.decisoes","measurements":[{"statistic":"COUNT","value":1.0}],...}
```

Tracing distribuído não entra: num monólito sem chamada a outro serviço, o id
de correlação no log mostra o mesmo. O ADR-006 descreve como migrar para
OpenTelemetry. Os dados continuam em memória, porque a persistência não faz
parte desta fase.

## Demonstração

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

Avaliados os nove casos, a fila de revisão fica `caso-demo-07` (75),
`caso-demo-02` (35) e `caso-demo-09` (30). Escalar o `caso-demo-09` o leva
ao topo.

Para volume, `GeradorDeMassaSintetica` gera transações com semente fixa: a
mesma semente produz a mesma massa em qualquer JVM.

```bash
./mvnw test -Dtest=CasosDeDemonstracaoTest
```

## Stack

- Java 25 (Temurin)
- Spring Boot 4.2.0 (WebMVC, Actuator e log estruturado ECS)
- Micrometer (métricas, via Actuator)
- Spring Security 7.2 (HTTP Basic e papéis)
- springdoc-openapi 3.3.0 (contrato e Swagger UI em `/docs`)
- Maven 3.9.16 via wrapper
- JaCoCo 0.8.16, com gate de 100% de linha e branch

## Como rodar

Requisitos: JDK 25 em `JAVA_HOME`.

```bash
# Senhas desta sessão, só no ambiente. Gere as suas; mínimo de 12 caracteres.
export FRAUDGUARD_SENHA_ANALISTA="$(head -c 24 /dev/urandom | base64 | tr -d '/+=')"
export FRAUDGUARD_SENHA_REVISOR="$(head -c 24 /dev/urandom | base64 | tr -d '/+=')"
export FRAUDGUARD_SENHA_ADMIN="$(head -c 24 /dev/urandom | base64 | tr -d '/+=')"

./mvnw spring-boot:run
curl http://127.0.0.1:8080/actuator/health/readiness   # {"status":"UP"}
# O log sai em JSON, uma linha por evento; para ler: ./mvnw spring-boot:run | jq -R 'fromjson? // .'
# Swagger UI: http://127.0.0.1:8080/docs (botão Authorize para o HTTP Basic)
```

A aplicação escuta só em `127.0.0.1`: HTTP Basic sem TLS só é aceitável sem
sair da máquina.

## Como verificar

```bash
scripts/verificar.sh
```

O script roda o mesmo que a CI: build limpo, testes, gate de cobertura e uma
fumaça HTTP sobre o jar empacotado. A fumaça confere que o jar não sobe sem
senha, sobe com senhas aleatórias e percorre 401, 403, o fluxo de revisão com
um caso escalado concluído por admin, o ciclo da contenção, as métricas só
para admin, o id de correlação, o log em JSON sem justificativa e o `/docs`. Os
testes geram senhas aleatórias a cada execução (`CredenciaisDeTeste`). Eles
incluem:

- health por HTTP real numa porta aleatória, com o resto do actuator fechado e
  as métricas exigindo credencial;
- direção das dependências entre `domain`, `application` e `infrastructure`,
  com a aplicação sem Spring, SLF4J nem Micrometer;
- varredura de todo arquivo versionável atrás de dado real ou segredo;
- cada regra no limite exato, logo abaixo e logo acima;
- determinismo: repetição e ordem embaralhada das regras dão a mesma avaliação
  e o mesmo score;
- cada limite de faixa do score (29/30 e 59/60);
- propriedades sobre mil transações sintéticas: a soma das contribuições é o
  score, e score zero equivale a nenhum alerta;
- imutabilidade das versões publicadas de regras e de modelo de score, por SHA-256;
- cada transição da revisão, as permitidas e as em conflito, e a trilha que
  só cresce;
- ordem da fila independente da ordem de inserção, testada com embaralhamento;
- abertura duplicada e revisões simultâneas, com intercalação determinística e
  com threads reais: um caso, uma transição, o resto em conflito;
- avaliação e score sem dependência da revisão;
- fluxo integrado: avaliar, encaminhar, revisar e sair da fila;
- a API por HTTP real: o fluxo dos casos de demonstração, cada 400, 404 e 409
  em ProblemDetail, revisões simultâneas (um 200 e o resto 409) e o contrato
  em `/docs` com todas as rotas;
- a borda HTTP sem acesso direto a outros adapters;
- a matriz rota × papel inteira por HTTP, o 401 sem revelar qual credencial
  falhou e o 403 do revisor sobre caso escalado;
- contenção: aplicar, reverter, aplicar de novo, os 409, a auditoria e a
  aplicação simultânea (um 201 e o resto 409);
- o balde do limite de taxa com relógio controlado, e o 429 com `Retry-After`;
- avaliação, score e revisão sem dependência da contenção;
- telemetria só do fato gravado: corrida perdida, ação recusada e reabertura
  não viram aviso, e oito threads disputando um caso geram um aviso só;
- cada linha de log com os campos combinados e cada contador com as etiquetas,
  sem a justificativa;
- o id de correlação aceito, recusado (espaço, quebra de linha, mais de 64
  caracteres) ou gerado, e o MDC limpo mesmo quando a requisição falha;
- os cenários críticos por HTTP real (aprovar, escalar e concluir como admin,
  conter e reverter, recusas), conferidos pelas métricas e pelo log
  capturado, sem justificativa, valor nem senha.

## Estrutura

```
src/main/java/dev/eriksonwilliam/fraudguard
├── domain/              transação, histórico e validação, sem framework e sem I/O
│   ├── regras/          as cinco regras, conjunto versionado, motor e avaliação
│   ├── score/           modelo de score, faixas, contribuições e calculadora
│   ├── decisao/         decisão (avaliação + score) e o evento TransacaoAvaliada
│   ├── revisao/         caso, estados, trilha de revisão e ordem da fila
│   └── contencao/       contenção simulada de conta e a trilha de auditoria
├── application/         casos de uso (avaliar, revisar, conter, limitar taxa) e portas, inclusive Telemetria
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
scripts/                     verificação local e fumaça
```

## Contribuição

Veja o [CONTRIBUTING](CONTRIBUTING.md).

## Licença

[MIT](LICENSE) — Erikson William.
