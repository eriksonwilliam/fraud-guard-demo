# fraud-guard-demo

Antifraude demonstrativo em Java e Spring Boot: regras explicáveis, score com
motivos, revisão humana e contenção, sem dado real.

A tese, a stack e as alternativas descartadas estão no
[ADR-000](docs/adr/000-tese-e-stack.md). O motor de regras está no
[ADR-001](docs/adr/001-motor-de-regras.md).

## Estado

**Fase 1 — domínio fictício e motor de regras.** Uma transação fictícia é
avaliada contra a versão de regras em vigor e o histórico da conta. A decisão
registra a versão usada e cada regra acionada, com motivo e evidência. A mesma
entrada produz sempre a mesma avaliação. Ainda não há score (fase 2) nem
endpoint HTTP de negócio.

| Fase | Issue | Conteúdo |
| --- | --- | --- |
| 0 | #1 | Esqueleto do projeto e ADR-000 |
| 1 | #2 | Domínio fictício e motor de regras |
| 2 | #3 | Score de risco explicável |
| 3 | #4 | Fila de revisão humana |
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

## Demonstração

Os casos fictícios de
[`CasosDeDemonstracao`](src/main/java/dev/eriksonwilliam/fraudguard/infrastructure/sintetico/CasosDeDemonstracao.java)
têm o resultado fixado em teste:

| Caso | Regras acionadas |
| --- | --- |
| `compra-comum` | nenhuma |
| `valor-alto` | R01 |
| `rajada` | R02 |
| `madrugada` | R03 |
| `pais-novo` | R04 |
| `categoria-de-risco` | R05 |
| `varios-motivos` | R01, R03, R04, R05 |
| `primeira-transacao-no-exterior` | nenhuma (sem histórico, não há hábito para comparar) |

Para volume, `GeradorDeMassaSintetica` gera transações com semente fixa: a
mesma semente produz a mesma massa em qualquer JVM.

```bash
./mvnw test -Dtest=CasosDeDemonstracaoTest
```

## Stack

- Java 25 (Temurin)
- Spring Boot 4.2.0 (WebMVC e Actuator)
- Maven 3.9.16 via wrapper
- JaCoCo 0.8.16, com gate de 100% de linha e branch

## Como rodar

Requisitos: JDK 25 em `JAVA_HOME`.

```bash
./mvnw spring-boot:run
curl http://127.0.0.1:8080/actuator/health/readiness   # {"status":"UP"}
```

A aplicação escuta só em `127.0.0.1`: não há autenticação até a fase 4.

## Como verificar

```bash
scripts/verificar.sh
```

O script roda o mesmo que a CI: build limpo, testes, gate de cobertura e uma
fumaça HTTP sobre o jar empacotado. Os testes incluem:

- health por HTTP real numa porta aleatória, com o actuator fechado;
- direção das dependências entre `domain`, `application` e `infrastructure`;
- varredura de todo arquivo versionável atrás de dado real ou segredo;
- cada regra no limite exato, logo abaixo e logo acima;
- determinismo: repetição e ordem embaralhada das regras dão a mesma avaliação;
- imutabilidade das versões de regras publicadas, por SHA-256.

## Estrutura

```
src/main/java/dev/eriksonwilliam/fraudguard
├── domain/              transação, histórico e validação, sem framework e sem I/O
│   └── regras/          as cinco regras, conjunto versionado, motor e avaliação
├── application/         caso de uso AvaliarTransacao e as portas
└── infrastructure/
    ├── regras/          leitura do conjunto versionado em JSON
    ├── memoria/         histórico e trilha de avaliações em memória
    ├── eventos/         publicação de TransacaoAvaliada
    └── sintetico/       massa sintética e casos de demonstração
src/main/resources/regras/   conjuntos de regras publicados
docs/adr/                    decisões de arquitetura
scripts/                     verificação local e fumaça
```

## Contribuição

Veja o [CONTRIBUTING](CONTRIBUTING.md).

## Licença

[MIT](LICENSE) — Erikson William.
