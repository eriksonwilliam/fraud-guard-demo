# ADR-005 — Papéis, contenção simulada e limite de taxa

- **Status:** aceito
- **Data:** 2026-12-14
- **Issue:** #5 (fase 4)

## Contexto

A API da fase 3b ([ADR-004](004-api-http.md)) estava aberta: qualquer
processo na máquina avaliava, revisava e dizia quem era o revisor no corpo da
requisição. A fase 4 pede:

- autenticação e autorização demonstrativas por papel (analista, revisor,
  admin);
- contenção simulada, reversível e auditada;
- validação de entrada, limite de taxa e tratamento seguro de erros;
- nenhum segredo no repositório.

O [ADR-003](003-fila-de-revisao-humana.md) também deixou para esta fase
restringir quem conclui um caso escalado.

## Decisão

### Autenticação: Spring Security com HTTP Basic

- **Usuários:** um usuário fictício por papel (`analista-demo-01`,
  `revisor-demo-01`, `admin-demo-01`), em memória.
- **Senhas:** vêm só de `FRAUDGUARD_SENHA_ANALISTA`, `_REVISOR` e `_ADMIN`.
  O `application.yaml` referencia as variáveis e não traz valor padrão.
- **Hash:** é feito na subida, com o codificador delegado do Spring Security
  (bcrypt). A senha em texto só existe durante a subida.
- **Sem senha, sem subida:** senha ausente ou com menos de 12 caracteres
  impede a aplicação de subir, com a variável que falta na mensagem. A
  fumaça confere isso sobre o jar.
- **Testes:** o `CredenciaisDeTeste`, um `EnvironmentPostProcessor` registrado
  só no classpath de teste, gera senhas aleatórias a cada execução. A fumaça
  e a CI fazem o mesmo. Nenhuma senha, nem de teste, é versionada.
- **Sem CSRF e sem sessão:** a API não usa cookie e a credencial vai em cada
  requisição, então não há sessão de navegador para forjar.
- **Rotas públicas:** só `/docs` (o contrato) e o actuator. Do actuator, só o
  health está exposto; o resto continua respondendo 404.
- **Quem age vem da credencial:** o corpo das ações de revisão e contenção
  tem só `{justificativa}`. Um campo `revisor` passa a ser campo desconhecido,
  e campo desconhecido agora é 400. Assim um cliente antigo não parece
  atendido.

### Papéis em hierarquia

ADMIN inclui REVISOR, que inclui ANALISTA (`RoleHierarchy`). Cada rota
declara só o papel mínimo:

| Rota | Papel mínimo |
| --- | --- |
| `POST /avaliacoes`, `GET /casos`, `GET /casos/{id}` | ANALISTA |
| aprovar, recusar ou escalar caso PENDENTE | REVISOR |
| concluir caso ESCALADO | ADMIN |
| aplicar ou reverter contenção, `GET /contencoes` | ADMIN |

Há dois níveis de verificação:

- **Rota:** o Spring Security barra a rota que o papel não alcança.
- **Domínio:** as regras que dependem de estado ficam no domínio, que recebe
  um `Usuario(nome, papel)` e lança `ErroDeAutorizacao`, mapeado para 403. Um
  caso ESCALADO só é concluído por ADMIN, e só ADMIN aplica ou reverte
  contenção. A rota não sabe o estado do caso, então essa regra não cabe nela.

O conflito de estado vem antes da autorização: agir sobre um caso concluído é
409 para qualquer papel.

### Contenção simulada de conta

O contexto da contenção fica em `domain/contencao`, com uma `Contencao` por
conta. A trilha de auditoria (`RegistroDeContencao`) só cresce, e cada
registro guarda ação, autor, papel, justificativa e instante, lido do
`Relogio`.

- **Ciclo de vida:**
  - aplicar → reverter → aplicar de novo continua a mesma trilha;
  - aplicar numa conta contida ou reverter uma conta livre é `ErroDeConflito`
    (409);
  - reverter uma conta que nunca foi contida é `NaoEncontrado` (404).
- **Atomicidade:** é a mesma da revisão (ADR-003).
  - A primeira aplicação usa `criarSeAusente`.
  - As seguintes usam `substituir`, condicionado à versão, que é o tamanho da
    trilha.
  - Oito aplicações simultâneas na mesma conta dão um 201 e sete 409.
- **Efeito simulado:**
  - com a contenção ativa, `POST /avaliacoes` devolve `contaContida: true`;
  - o score e a explicação não mudam, porque a contenção é uma decisão humana
    sobre a conta, não um sinal de risco da transação;
  - nada sai da demonstração.
- **Só conta:** a contenção de transação ficou fora, porque a transação já
  tem o caso de revisão como mecanismo de retenção.
- **Fronteira:** `regras`, `score`, `decisao` e `revisao` não importam
  `contencao`, e o `FronteiraDeCamadasTest` garante isso. Só a borda HTTP
  junta a avaliação e a contenção, na resposta.

### Limite de taxa: token bucket próprio, por IP

O `LimitarTaxa` fica em `application`, com o `Relogio` injetado. Ele usa o
formato GCRA, equivalente ao balde de fichas: guarda, por cliente, o instante
teórico em que o balde volta a ficar cheio.

- **Aritmética:** só `Instant` e `Duration`, sem ponto flutuante.
- **Requisição barrada:** não consome ficha.
- **Memória:** o cliente cujo balde encheu de novo sai do mapa.
- **Padrão:** rajada de 120 requisições, repostas a 120 por minuto,
  configurável.

O `FiltroDeLimiteDeTaxa` roda antes da autenticação, para frear também
tentativa de senha por força bruta.

- **Chave do balde:** o IP da conexão (`getRemoteAddr`). O `X-Forwarded-For`
  é ignorado, porque sem proxy confiável na frente esse cabeçalho é escolhido
  pelo cliente.
- **Exceção:** o health do actuator fica de fora, para o orquestrador não ser
  barrado.
- **Resposta:** 429 em ProblemDetail, com `Retry-After` em segundos,
  arredondado para cima.

### Entrada e erros

- **Tamanho máximo na borda:** ids até 64 caracteres e justificativa até 500.
  Não é regra de negócio; é proteção contra entrada desproporcional que iria
  parar na trilha e nos logs. Obrigatoriedade e formato continuam no domínio.
- **Campo desconhecido:** é 400
  (`spring.jackson.deserialization.fail-on-unknown-properties`).
- **Formato dos erros:** 401, 403 e 429 saem em ProblemDetail, pelo mesmo
  `TratamentoDeErros` dos erros de domínio. O ponto de entrada da
  autenticação, o tratador de acesso negado e o filtro de taxa delegam ao
  `HandlerExceptionResolver`.
- **401 opaco:** usuário inexistente e senha errada dão a mesma resposta, com
  `WWW-Authenticate: Basic`, sem revelar quais usuários existem.

## Alternativas consideradas

- **Filtro de credenciais escrito à mão.** Evitaria a dependência. Mas
  comparar senha em tempo constante, guardar hash e expressar a matriz de
  papéis é exatamente o que o Spring Security já faz e já foi auditado. Em
  código de segurança, a regra de preferir a stdlib perde para a de não
  inventar.
- **JWT ou OAuth2.** Pressupõe um emissor de token, que a demonstração não
  tem. HTTP Basic sobre loopback é suficiente para mostrar autorização por
  papel.
- **Bucket4j.** É mais uma dependência para cerca de 60 linhas de aritmética.
  Também precisaria de adaptação para o relógio injetado dos testes.
- **Limite por usuário autenticado.** Não protegeria contra força bruta na
  própria autenticação, que acontece antes de haver usuário.
- **Contenção mudando o score ou recusando a avaliação.** Misturaria uma
  decisão humana com o sinal de risco e quebraria a explicabilidade do score
  (ADR-002).
- **Senhas de teste fixas em `src/test/resources`.** São fictícias, mas
  teriam a forma de credencial versionada, que o critério de aceite proíbe.

## Consequências

- **Credencial obrigatória:** subir a aplicação exige exportar as três
  variáveis. O README mostra como gerar senhas aleatórias.
- **Revisor da credencial:** o revisor que antes vinha no corpo não é mais
  aceito, como o ADR-004 já previa.
- **Contexto sem servidor web:** a configuração de segurança só existe com o
  servidor servlet. Os testes de caso de uso que sobem o contexto sem web não
  dependem dela.
- **Custo do bcrypt:** cada requisição autenticada paga uma verificação
  bcrypt. É aceitável na demonstração; com volume real, o caminho seria token
  de sessão curta.
- **Escopo do limite:** o limite de taxa é por instância, em memória. Com
  mais de uma instância, cada uma tem o seu.
