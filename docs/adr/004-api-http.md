# ADR-004 — API HTTP com ProblemDetail e OpenAPI gerado

- **Status:** aceito
- **Data:** 2026-12-14
- **Issue:** #12 (fase 3b)

## Contexto

Avaliação e revisão humana já existiam como casos de uso
([ADR-002](002-score-explicavel.md), [ADR-003](003-fila-de-revisao-humana.md)),
mas só eram alcançáveis por teste. A fase 4 (#5) vai acrescentar autenticação,
papéis e contenção, e precisa de uma superfície HTTP sobre a qual agir. Esta
fase expõe essa superfície sem mudar nenhuma regra de negócio.

## Decisão

### Rotas

| Método e rota | Caso de uso | Sucesso | Erros |
| --- | --- | --- | --- |
| `POST /avaliacoes` | `AvaliarTransacao` | 201 | 400 |
| `GET /casos` | `ConsultarCasos.fila` | 200 | — |
| `GET /casos/{casoId}` | `ConsultarCasos.detalhe` | 200 | 404 |
| `POST /casos/{casoId}/aprovacao` | `RevisarCaso.aprovar` | 200 | 400, 404, 409 |
| `POST /casos/{casoId}/recusa` | `RevisarCaso.recusar` | 200 | 400, 404, 409 |
| `POST /casos/{casoId}/escalada` | `RevisarCaso.escalar` | 200 | 400, 404, 409 |

- **Ações como sub-recursos.** Aprovar, recusar e escalar são três
  `POST` em vez de um `PATCH` no estado. O cliente pede uma ação, e o domínio
  decide o estado resultante; um `PATCH {"estado":"APROVADO"}` sugeriria que o
  cliente define o estado e esconderia a máquina de estados.
- **`POST /avaliacoes` devolve 201** com a decisão e o `casoId`, que é nulo
  quando a faixa é BAIXO. O caso já existe na resposta, porque o
  encaminhamento à revisão escuta o evento de forma síncrona.
- **Revisor no corpo.** Até a fase 4, `{revisor, justificativa}` vêm no corpo.
  Com autenticação, o revisor passa a vir da credencial, e o corpo fica só
  com a justificativa.
- **Reavaliação sem regra nova.** Enviar de novo a mesma transação reavalia,
  como o caso de uso já fazia, e não reabre o caso.

### Casca fina

Os controllers ficam em `infrastructure/http` e só traduzem: corpo para
objeto do domínio, chamada ao caso de uso, resultado para DTO de resposta.

- **Validação:** a da entrada é a do próprio domínio, e nenhuma regra é
  repetida na borda.
- **DTOs próprios:** as respostas são records da borda (`Respostas`), não os
  records do domínio. Assim, mudar o domínio não muda o contrato sem que a
  borda mude junto.
- **Fronteira testada:** o `FronteiraDeCamadasTest` proíbe a borda de importar
  outros adapters (memória, eventos, leitores). Ela só fala com casos de uso e
  domínio.

O valor da transação é `Long` na requisição. O Jackson 3 recusa primitivo
ausente antes do domínio, com uma mensagem genérica; com o tipo boxeado, a
ausência chega ao domínio e volta como "valor da transação X é obrigatório".

### Erros em ProblemDetail (RFC 9457)

Todo erro sai como `application/problem+json`, com `status`, `title` e
`detail`:

| Erro | Status |
| --- | --- |
| `ErroDeValidacao`, JSON malformado, enum desconhecido, corpo ausente | 400 |
| `NaoEncontrado`, rota inexistente | 404 |
| `ErroDeConflito`, inclusive a revisão que perdeu a corrida (ADR-003) | 409 |
| método não suportado | 405 |
| qualquer outro | 500 |

No 500, o erro vai inteiro para o log e sai genérico, sem stacktrace e sem
mensagem interna.

O `TratamentoDeErros` estende `ResponseEntityExceptionHandler`. Assim, os
erros do próprio Spring e os de domínio ficam no mesmo advice. Com dois
advices, o handler genérico de `Exception` poderia capturar um JSON malformado
antes do handler do Spring e devolvê-lo como 500.

### OpenAPI gerado pelo springdoc

O contrato é gerado pelo springdoc-openapi 3.3.0 a partir dos controllers.

- **Endereços:** o contrato fica em `/docs/openapi.json` e a Swagger UI em
  `/docs`, que redireciona para `/swagger-ui/index.html`.
- **Compatibilidade:** a versão 3.3.0 é construída sobre o Spring Boot 4.2.0,
  a mesma do projeto, e traz Jackson 3.1.8, sem segundo Jackson de databind.
  Ela foi verificada subindo o jar.
- **Escopo:** o contrato documenta só a API de negócio (`paths-to-match`),
  sem o actuator.
- **Respostas de erro:** cada rota documenta as suas, com o schema
  `ProblemDetail`.

## Alternativas consideradas

- **`openapi.json` escrito à mão, mais Swagger UI.** Evitaria a dependência.
  O documento, porém, pode divergir do código sem ninguém notar, a menos que
  um teste compare rota por rota, e esse teste seria um gerador parcial. A
  regra da casa manda escrever à mão quando o framework não gera, e no Spring
  o gerador padrão é o springdoc. Fica como alternativa se uma versão futura
  do springdoc deixar de acompanhar o Boot.
- **Mapear erros só com `@ResponseStatus` nas exceções.** Exigiria anotação
  Spring no domínio, o que o `FronteiraDeCamadasTest` proíbe.
- **`PATCH /casos/{id}` com o estado desejado.** Descartado pelo motivo acima:
  a ação é do cliente, o estado é do domínio.
- **Testar com MockMvc.** É mais rápido, mas não passa pela serialização real
  nem pelo servidor. Os testes da API sobem a aplicação numa porta aleatória
  e falam HTTP de verdade, como o `HealthEndpointTest`.

## Consequências

- A aplicação continua escutando só em `127.0.0.1`, porque não há
  autenticação até a fase 4.
- Cada teste HTTP recebe um contexto Spring novo (`@DirtiesContext`), porque o
  estado é em memória. Isso custa alguns segundos por teste, em troca de
  testes que não dependem da ordem.
- A fumaça sobre o jar passa a exercitar o caminho principal da API:
  1. avaliar uma transação MÉDIO;
  2. achar o caso na fila;
  3. aprovar;
  4. receber 409 ao repetir a aprovação;
  5. receber 404 num caso inexistente;
  6. abrir o `/docs`.
- A dependência nova é uma só (springdoc, com swagger-core e a Swagger UI).
