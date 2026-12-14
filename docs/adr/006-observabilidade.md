# ADR-006 — Observabilidade: log estruturado, métricas e correlação

- **Status:** aceito
- **Data:** 2026-12-14
- **Issue:** #6 (fase 5)

## Contexto

Até a fase 4 a aplicação decidia, revisava e continha sem deixar rastro para
quem opera. O único log era o do erro inesperado (500), e do actuator só o
health estava exposto. A fase 5 pede:

- logs estruturados sem dado sensível ou real;
- métricas e health checks;
- testes dos cenários críticos (aprovar, revisar, conter) com dados sintéticos;
- logs e métricas que permitam acompanhar as decisões sem expor dado real.

Tracing distribuído e persistência não fazem parte da issue, e ficaram de fora
por decisão explícita (ver Alternativas).

## Decisão

### Uma porta de telemetria na aplicação

Os casos de uso avisam a porta `Telemetria` depois que o fato está gravado:

| Aviso | Quem avisa |
| --- | --- |
| `transacaoAvaliada(decisao, duracao)` | `AvaliarTransacao` |
| `casoAberto(caso)` | `AbrirCaso`, só quando foi esta chamada que abriu |
| `casoRevisado(caso)` | `RevisarCaso`, só quando a gravação venceu |
| `contencaoAlterada(contencao)` | `ConterConta`, só quando a gravação venceu |
| `requisicaoRecusada(motivo)` | a borda HTTP, no 401, 403 e 429 |

- **Fato gravado, não tentativa:** uma ação que falhou, inclusive a que
  perdeu a corrida com `ErroDeConflito`, não vira aviso. Reabrir um caso que
  já existe também não. Os testes de concorrência conferem que oito threads
  disputando o mesmo caso produzem exatamente um aviso.
- **Duração pelo relógio injetado:** a avaliação mede o próprio tempo pela
  porta `Relogio`. Os testes usam o relógio que avança e conhecem a duração
  exata.
- **Aplicação sem framework:** o teste de fronteira agora proíbe a camada de
  aplicação de importar Spring, Jakarta, SLF4J e Micrometer. O que vira log e
  o que vira métrica é decisão do adapter.

### Adapter: log estruturado e Micrometer

`TelemetriaEmLogEMetricas` transforma cada aviso numa linha de log e num
incremento de métrica.

- **Log em JSON (ECS):** é o formato estruturado nativo do Spring Boot
  (`logging.structured.format.console: ecs`), sem biblioteca a mais. Cada
  evento leva um campo `evento` (`transacao_avaliada`, `caso_aberto`,
  `caso_revisado`, `contencao_alterada`, `requisicao_recusada`) e os campos
  dele no nível de cima do JSON.
- **O que vai no log:** só ids fictícios (transação, conta, caso), versões,
  enums (resultado, faixa, ação, estado, papel, motivo), ids de regra, o nome
  do usuário de demonstração e a duração.
- **O que nunca vai:** valor em centavos, justificativa, explicação do score
  e credencial. Justificativa é texto livre e pode trazer o que não deveria.
  Dois testes plantam texto marcado nas justificativas e conferem que ele não
  aparece no log. Um deles roda sobre HTTP real e também confere o valor da
  transação e as senhas.
- **Métricas:**

  | Métrica | Etiquetas |
  | --- | --- |
  | `fraudguard.decisoes` | `resultado`, `faixa` |
  | `fraudguard.avaliacao.duracao` (timer) | — |
  | `fraudguard.regras.acionadas` | `regra` |
  | `fraudguard.casos.abertos` | `faixa` |
  | `fraudguard.casos.revisoes` | `acao`, `estado` |
  | `fraudguard.contencoes` | `acao` |
  | `fraudguard.requisicoes.recusadas` | `motivo` |

- **Cardinalidade:** as etiquetas são só enums e ids de regra, conjuntos
  fechados e pequenos. Id de conta, transação ou caso nunca vira etiqueta,
  porque cada valor novo criaria uma série nova.

### Exposição

- **Métricas:** `/actuator/metrics` passa a ser exposto, só para ADMIN. Por
  elas dá para ver o volume de decisões por faixa e as regras mais acionadas.
  Também dá para notar uma rajada de 401, o que é informação útil a quem ataca.
- **Health:** liveness e readiness continuam abertos e sem detalhes. O
  orquestrador não tem credencial.
- **O resto do actuator:** continua respondendo 404.

### Correlação no lugar de tracing

- **O filtro:** `FiltroDeCorrelacao` roda antes de todos os outros,
  inclusive da segurança. Assim o 401 e o 429 também saem correlacionados.
- **O id:** é o recebido em `X-Request-Id`, desde que tenha de 1 a 64
  caracteres de `[A-Za-z0-9._-]`. Do contrário, é gerado pela porta
  `GeradorDeId` (UUID aleatório). Um id recebido fora desse padrão é
  descartado: ele vai para o log, e um cliente não pode injetar quebra de
  linha nem campo falso por ali.
- **No log:** o id, o método e o caminho entram no MDC e aparecem em toda
  linha de log da requisição.
- **Na resposta:** o id volta no cabeçalho `X-Request-Id`, inclusive em
  respostas de erro.

## Alternativas consideradas

- **Tracing com OpenTelemetry** (bridge do Micrometer Tracing e exportador
  OTLP). São duas dependências e um adapter real fora da cobertura. Num
  monólito sem chamada a outro serviço, o trace teria um trecho só e quase
  não mostraria nada a mais que o id no log. Para migrar:
  - adicionar o bridge;
  - trocar o `GeradorDeId` do filtro pelo trace id do contexto;
  - manter o mesmo cabeçalho de resposta.
- **Log e métrica direto nos casos de uso.** É mais curto, mas a aplicação
  passaria a depender de SLF4J e Micrometer, e os testes de caso de uso não
  teriam como conferir o que foi avisado sem capturar log.
- **Prometheus (`/actuator/prometheus`).** É mais uma dependência
  (`micrometer-registry-prometheus`) sem coletor na demonstração. O endpoint
  `metrics` já mostra os mesmos contadores. Para adicioná-lo, basta a
  dependência e a mesma regra de ADMIN.
- **Logback com encoder próprio ou logstash-encoder.** O formato ECS do Spring
  Boot já entrega JSON com MDC e pares chave-valor do SLF4J.
- **Persistência (Postgres, Flyway).** Não está na issue #6. As portas
  `abrirSeAusente`, `criarSeAusente` e `substituir` já têm a semântica atômica
  que um repositório em banco precisa. Se a persistência for pedida, ganha
  issue e ADR próprios.

## Consequências

- **Log da aplicação em JSON:** a saída de `spring-boot:run` e a dos testes
  passam a ser JSON, uma linha por evento. Para ler no terminal, convém um
  filtro como `jq`.
- **Contadores voláteis:** as métricas vivem em memória e zeram ao
  reiniciar, como os casos e as contenções.
- **Construtores dos casos de uso:** `AvaliarTransacao`, `AbrirCaso`,
  `RevisarCaso` e `ConterConta` agora recebem a telemetria. Os testes usam
  `TelemetriaGravada`, um fake escrito à mão.
- **Novo campo no log:** um campo de log a mais exige decidir se ele é dado
  sensível. O teste com texto marcado só pega a justificativa, o valor e as
  senhas.
