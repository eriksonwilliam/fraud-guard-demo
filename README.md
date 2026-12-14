# fraud-guard-demo

Antifraude demonstrativo em Java e Spring Boot: regras explicáveis, score com
motivos, revisão humana e contenção, sem dado real.

A tese, a stack e as alternativas descartadas estão no
[ADR-000](docs/adr/000-tese-e-stack.md). O motor de regras está no
[ADR-001](docs/adr/001-motor-de-regras.md), o score no
[ADR-002](docs/adr/002-score-explicavel.md), a revisão humana no
[ADR-003](docs/adr/003-fila-de-revisao-humana.md) e a API HTTP no
[ADR-004](docs/adr/004-api-http.md).

## Estado

**Fase 3b — API HTTP com OpenAPI.** Uma transação fictícia é avaliada
contra as regras em vigor e o histórico da conta. Cada regra acionada soma o
seu peso a um score de 0 a 100, classificado em faixa de risco e acompanhado
de uma explicação legível. Decisões de risco MÉDIO ou ALTO abrem um caso numa
fila de revisão, onde uma pessoa aprova, recusa ou escala, sempre com
justificativa. Cada ação fica numa trilha de auditoria que só cresce. Tudo isso
está exposto por HTTP, com o contrato OpenAPI em `/docs`. Ainda não há
autenticação, papéis nem contenção (fase 4).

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
| `POST /avaliacoes` | avalia uma transação fictícia; MÉDIO e ALTO devolvem o `casoId` aberto | 201, 400 |
| `GET /casos` | fila de revisão, em ordem de prioridade | 200 |
| `GET /casos/{casoId}` | decisão e trilha completa do caso | 200, 404 |
| `POST /casos/{casoId}/aprovacao` | aprova | 200, 400, 404, 409 |
| `POST /casos/{casoId}/recusa` | recusa | 200, 400, 404, 409 |
| `POST /casos/{casoId}/escalada` | escala para o topo da fila | 200, 400, 404, 409 |

Todo erro sai em `application/problem+json` (RFC 9457):

- **400:** entrada inválida;
- **404:** caso inexistente;
- **409:** a ação não cabe no estado do caso, ou outra revisão gravou antes;
- **500:** erro inesperado, com corpo genérico e o detalhe só no log.

```bash
curl -s -X POST http://127.0.0.1:8080/avaliacoes -H 'Content-Type: application/json' -d '{
  "id": "tx-exemplo-01", "contaId": "conta-exemplo-01", "valorEmCentavos": 650000,
  "tipo": "PAGAMENTO", "canal": "APLICATIVO", "categoriaDoComerciante": "eletronicos",
  "pais": "BR", "ocorridaEm": "2026-03-10T14:30:00Z"}'
# 201: score 35, faixa MEDIO, "casoId": "caso-tx-exemplo-01"

curl -s http://127.0.0.1:8080/casos
curl -s -X POST http://127.0.0.1:8080/casos/caso-tx-exemplo-01/aprovacao \
  -H 'Content-Type: application/json' \
  -d '{"revisor": "revisor-demo-01", "justificativa": "titular confirmou a compra"}'
# 200 na primeira vez; 409 se repetir
```

Dinheiro vai em centavos e instantes em ISO-8601 UTC. Até a fase 4, o revisor
vem no corpo da requisição.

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
- Spring Boot 4.2.0 (WebMVC e Actuator)
- springdoc-openapi 3.3.0 (contrato e Swagger UI em `/docs`)
- Maven 3.9.16 via wrapper
- JaCoCo 0.8.16, com gate de 100% de linha e branch

## Como rodar

Requisitos: JDK 25 em `JAVA_HOME`.

```bash
./mvnw spring-boot:run
curl http://127.0.0.1:8080/actuator/health/readiness   # {"status":"UP"}
# Swagger UI: http://127.0.0.1:8080/docs
```

A aplicação escuta só em `127.0.0.1`: não há autenticação até a fase 4.

## Como verificar

```bash
scripts/verificar.sh
```

O script roda o mesmo que a CI: build limpo, testes, gate de cobertura e uma
fumaça HTTP sobre o jar empacotado. A fumaça avalia uma transação MÉDIO,
aprova o caso, confere o 409 ao repetir e abre o `/docs`. Os testes incluem:

- health por HTTP real numa porta aleatória, com o actuator fechado;
- direção das dependências entre `domain`, `application` e `infrastructure`;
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
- a borda HTTP sem acesso direto a outros adapters.

## Estrutura

```
src/main/java/dev/eriksonwilliam/fraudguard
├── domain/              transação, histórico e validação, sem framework e sem I/O
│   ├── regras/          as cinco regras, conjunto versionado, motor e avaliação
│   ├── score/           modelo de score, faixas, contribuições e calculadora
│   ├── decisao/         decisão (avaliação + score) e o evento TransacaoAvaliada
│   └── revisao/         caso, estados, trilha de revisão e ordem da fila
├── application/         casos de uso (avaliar, abrir, consultar, revisar) e portas
└── infrastructure/
    ├── http/            API HTTP, erros em ProblemDetail e cabeçalho do OpenAPI
    ├── json/            leitura dos arquivos versionados
    ├── regras/          leitor do conjunto de regras
    ├── score/           leitor do modelo de score
    ├── memoria/         histórico, decisões e casos em memória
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
