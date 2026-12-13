# fraud-guard-demo

Antifraude demonstrativo em Java e Spring Boot: regras explicáveis, score com
motivos, revisão humana e contenção, sem dado real.

A tese, a stack e as alternativas descartadas estão no
[ADR-000](docs/adr/000-tese-e-stack.md).

## Estado

**Fase 0 — esqueleto.** A aplicação compila, sobe e responde ao health. Ainda
não há regra de negócio.

| Fase | Issue | Conteúdo |
| --- | --- | --- |
| 0 | #1 | Esqueleto do projeto e ADR-000 |
| 1 | #2 | Domínio fictício e motor de regras |
| 2 | #3 | Score de risco explicável |
| 3 | #4 | Fila de revisão humana |
| 4 | #5 | Segurança e contenção |
| 5 | #6 | Observabilidade e testes |
| 6 | #7 | README final e release |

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
- varredura de todo arquivo versionável atrás de dado real ou segredo.

## Estrutura

```
src/main/java/dev/eriksonwilliam/fraudguard
├── domain/          regras puras, sem framework e sem I/O
├── application/     casos de uso e portas
└── infrastructure/  adapters
docs/adr/            decisões de arquitetura
scripts/             verificação local e fumaça
```

## Contribuição

Veja o [CONTRIBUTING](CONTRIBUTING.md).

## Licença

[MIT](LICENSE) — Erikson William.
