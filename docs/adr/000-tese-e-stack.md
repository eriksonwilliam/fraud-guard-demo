# ADR-000 — Tese do projeto e stack

- **Status:** aceito
- **Data:** 2026-12-13
- **Issue:** #1 (fase 0)

## Contexto

O `fraud-guard-demo` é um antifraude **demonstrativo**. O roteiro está nas
issues #2 a #7: motor de regras sobre um domínio fictício (fase 1), score de
risco explicável (fase 2), fila de revisão humana (fase 3), segurança e
contenção (fase 4), observabilidade (fase 5) e release (fase 6).

Antes de escrever código de domínio, a fase 0 fixa duas coisas: a tese que
orienta todas as fases, para que cada decisão posterior possa ser conferida
contra ela, e a stack, o build e a estrutura de pacotes.

## Decisão

### Tese

1. **Regras explicáveis, não modelo opaco.** O risco é avaliado por regras
   determinísticas, configuráveis e versionadas. O mesmo insumo produz sempre
   o mesmo resultado (#2).
2. **Score com motivos.** O score é a composição visível da contribuição de
   cada regra acionada. Toda decisão carrega os motivos que a justificam e
   nenhuma parte do número fica sem explicação (#3).
3. **Revisão humana na zona de dúvida.** Casos de risco intermediário ou alto
   vão para uma pessoa, que decide com justificativa obrigatória e deixa trilha
   de auditoria. O sistema recomenda; quem conclui o caso é o revisor (#4).
4. **Contenção autorizada, auditada e reversível.** Bloquear ou limitar uma
   conta ou transação fictícia exige papel autorizado, fica registrado e pode
   ser desfeito (#5).
5. **Somente dados fictícios.** Nenhum dado real, credencial ou segredo, em
   código, exemplo ou teste. Isso vale como critério de aceite de toda fase e
   é verificado automaticamente (ver Consequências).

Os limiares, as faixas de risco e as regras concretas **não** são decididos
aqui: pertencem às fases 1 e 2 e serão registrados nos ADRs delas.

### Versões

| Componente | Versão | Evidência |
| --- | --- | --- |
| Java | **25** (Temurin 25.0.5 LTS, local e CI) | Spring Boot 4.2.0 suporta do Java 17 ao 27 [1] |
| Spring Boot | **4.2.0** | GA no Maven Central [2]; mesma versão já em uso nos projetos irmãos do autor |
| Maven | **3.9.16** via Maven Wrapper | Spring Boot 4.2.0 exige Maven 3.6.3+ [1] |
| JaCoCo | **0.8.16** | Gate de 100% de linha e branch na fase `verify` |

A compatibilidade foi conferida rodando `./mvnw verify` em JDK 25, com a
aplicação no ar numa porta real e o health respondendo por HTTP, e
`scripts/smoke-http.sh` sobre o jar empacotado.

### Build e pacotes

Maven com wrapper e `spring-boot-starter-parent` 4.2.0. Dependências de
produção: apenas `spring-boot-starter-webmvc` e `spring-boot-starter-actuator`
(health). Pacote base `dev.eriksonwilliam.fraudguard`, em arquitetura hexagonal:

```
dev.eriksonwilliam.fraudguard
├── domain/          regras de antifraude fictício, sem framework e sem I/O
├── application/     casos de uso e portas
└── infrastructure/  adapters: borda HTTP, persistência, relógio, dados fictícios
```

A aplicação escuta só em `127.0.0.1` e expõe do actuator apenas o health, sem
detalhes nem componentes.

## Alternativas consideradas

- **Modelo de machine learning para o score.** Pode capturar padrões que
  regras não capturam, mas contradiz a tese: a explicação viria de uma
  aproximação posterior (importância de atributo), não da própria decisão, e o
  revisor humano não teria motivos auditáveis. Fora de escopo para uma
  demonstração cujo objetivo é a explicabilidade.
- **Decisão automática sem revisão humana.** Mais simples, mas a parte cara de
  errar em antifraude é a zona de dúvida. Tirar a pessoa do caminho tira
  justamente o que o projeto quer demonstrar.
- **Spring Modulith desde a fase 0.** Os módulos naturais (regras, score,
  revisão, contenção) só passam a existir a partir da fase 1. Um
  `ApplicationModules.verify()` sem módulos passaria sem verificar nada.
  **Adiado:** volta à mesa quando a fase 1 criar o primeiro módulo de negócio.
- **OpenAPI em `/docs` desde a fase 0.** O padrão do autor exige OpenAPI em
  `/docs`, mas a fase 0 não tem nenhum endpoint de negócio. **Adiado** para o
  primeiro endpoint HTTP de negócio.
- **Java 21 com Spring Boot 3.x.** Base mais conhecida, mas nasceria uma
  geração atrás. Java 25 é LTS e o Boot 4.2 o suporta oficialmente [1].
- **Microserviços por etapa (regras, score, revisão).** Não há escala, time ou
  ciclo de deploy independente que justifique. Um único deployável com
  fronteiras internas é suficiente.
- **Quarkus.** Startup e memória menores, mas densidade de container não é
  requisito aqui e a stack planejada do projeto é Spring.
- **Gradle.** Equivalente técnico; Maven por convenção do autor.

## Consequências

- O gate de cobertura (100% de linha e branch, só o entrypoint fora) está
  ativo desde já. Na fase 0 não há código além do entrypoint, então ele passa
  com zero classes analisadas. Uma classe sem teste no domínio quebra o build;
  isso foi conferido nesta fase.
- `FronteiraDeCamadasTest` quebra o build se `domain` importar Spring, Jakarta,
  `application` ou `infrastructure`, ou se `application` importar
  `infrastructure`.
- `SemDadoRealTest` varre todo arquivo versionável atrás de CPF ou CNPJ
  formatado, número de cartão válido pelo Luhn, chave privada, token de nuvem e
  e-mail fora dos domínios reservados. A massa sintética da fase 1 precisa ser
  gerada de forma que não pareça documento ou cartão real. Se algum formato
  realista for necessário, a exceção é decidida e registrada na própria fase 1.
- Sem autenticação até a fase 4: a aplicação não deve ser exposta fora do
  loopback.

## Fontes

Consultadas em 2026-12-13.

1. Spring Boot 4.2.0 — System Requirements: <https://docs.spring.io/spring-boot/system-requirements.html>
2. Maven Central — `spring-boot-starter-parent`: <https://repo1.maven.org/maven2/org/springframework/boot/spring-boot-starter-parent/maven-metadata.xml>
