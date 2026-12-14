# ADR-003 — Fila de revisão humana com trilha só de acréscimo

- **Status:** aceito
- **Data:** 2026-12-13
- **Issue:** #4 (fase 3)

## Contexto

A fase 3 pede que casos fictícios de risco intermediário ou alto cheguem a uma
pessoa, que decide com justificativa obrigatória. A decisão fica registrada
numa trilha de auditoria, e o caso revisado sai da fila. O
[ADR-002](002-score-explicavel.md) deixou para esta fase a escolha de quais
faixas vão para revisão. O [ADR-001](001-motor-de-regras.md) deixou a
reavaliação do Spring Modulith, que vale agora que a revisão é o segundo
contexto de negócio.

## Decisão

### Encaminhamento por evento, só MÉDIO e ALTO

Decisões de faixa **MÉDIO** ou **ALTO** abrem caso; **BAIXO** não. O caso é
aberto por um listener síncrono de `TransacaoAvaliada`
(`EncaminhamentoParaRevisao`), que chama o caso de uso `AbrirCaso`. Assim a
avaliação não sabe que a revisão existe: `AvaliarTransacao` não mudou. Quando
o evento chega, a decisão já está registrada.

O id do caso é `caso-<transacaoId>`, um caso por transação. Reavaliar a mesma
transação não abre outro caso e não altera o existente: o caso revisa a
decisão que o abriu, guardada inteira (score, explicação, regras acionadas e
evidências). Não é preciso gerador de id.

A idempotência vale também depois da conclusão. Reavaliar uma transação cujo
caso está APROVADO ou RECUSADO devolve esse caso como está, sem reabrir e sem
acrescentar nada à trilha, mesmo que a nova decisão tenha score maior.
Repetir a ação que concluiu o caso (aprovar um caso aprovado) não é tratado
como sucesso silencioso: é `ErroDeConflito`, como qualquer ação sobre um caso
concluído, e a trilha não muda.

### Máquina de estados

```
PENDENTE ──aprovar──▶ APROVADO
   │     ──recusar──▶ RECUSADO
   └─────escalar──▶ ESCALADO ──aprovar──▶ APROVADO
                             ──recusar──▶ RECUSADO
```

- APROVADO e RECUSADO são finais.
- Qualquer ação fora da tabela é `ErroDeConflito`: agir sobre caso concluído,
  escalar duas vezes. Quando houver borda HTTP, vira 409.
- Caso inexistente é `NaoEncontrado`, que vira 404.
- Revisor vazio ou justificativa vazia ou em branco é `ErroDeValidacao`, que
  vira 400. Não há tamanho mínimo de justificativa.
- Uma ação que falha não altera o caso guardado.
- **Escalar até a fase 4:** o caso escalado continua na fila, no topo, e
  qualquer revisor pode concluí-lo. Restringir quem conclui um caso escalado
  depende de papéis, que são escopo da fase 4 (#5).

### Trilha só de acréscimo

`Caso` é imutável. Cada ação devolve um novo caso com uma entrada a mais na
trilha, e o estado atual é o da última entrada. Cada `RegistroDeRevisao` guarda
ação, autor, justificativa, instante e estado resultante; o estado anterior é
o da entrada anterior.

A primeira entrada é sempre a abertura, feita pelo autor `sistema`, com a
explicação do score como justificativa. Um instante anterior ao último
registro é recusado, então a trilha nunca volta no tempo. O instante vem da
porta `Relogio`, nunca do chamador. É o primeiro relógio do projeto, injetado
para que os testes sejam determinísticos.

### Ordem da fila

A fila mostra os casos PENDENTE e ESCALADO, nesta ordem de prioridade:

1. escalados primeiro;
2. maior score;
3. o mais antigo;
4. id, para desempatar.

É uma ordem total, então não depende da ordem em que os casos foram guardados
(testado com embaralhamento). Caso concluído sai da fila, mas continua
consultável com a trilha completa (`ConsultarCasos.detalhe`).

### Concorrência: abertura atômica e troca condicionada à versão

Abertura e revisão podem chegar ao mesmo tempo: duas avaliações da mesma
transação, ou dois revisores agindo sobre o mesmo caso. Ler, decidir e gravar
em passos separados deixaria uma janela em que as duas operações "vencem" e a
segunda apaga a primeira da trilha. Por isso a porta `RepositorioDeCasos` não
tem gravação que sobrescreva sem conferir o que está guardado. As duas
escritas são atômicas por caso:

- **`abrirSeAusente(novo)`** guarda o caso só se o id ainda não existir e
  devolve o que ficou guardado. Duas aberturas simultâneas guardam um caso e
  devolvem o mesmo caso às duas.
- **`substituir(lido, revisado)`** troca o caso só se o guardado ainda estiver
  na versão lida; senão devolve `false` e não altera nada. A versão é o
  tamanho da trilha (`Caso.versao()`): como a trilha só cresce, duas versões
  do mesmo caso nunca têm o mesmo número, e não é preciso um contador à parte.

`RevisarCaso` lê o caso, aplica a ação no domínio e tenta substituir. Se a
troca falha, a ação termina em `ErroDeConflito` (409 na borda), **sem nova
tentativa automática**. O revisor decidiu olhando um estado que não existe
mais: se outro aprovou no meio, recusar por cima seria decidir às cegas. Ele
precisa consultar o caso de novo. Duas revisões simultâneas do mesmo caso
produzem, portanto, exatamente uma transição e um `ErroDeConflito`.

Se a revisão concorrente já tiver gravado antes da leitura, o conflito vem da
própria máquina de estados ("caso X está APROVADO e não aceita RECUSAR"). Em
qualquer ordem, o resultado é o mesmo: uma transição.

No adapter em memória, cada método é `synchronized` no repositório inteiro.
Isso basta para a demonstração. Um adapter com banco faria o mesmo com chave
primária no id (abertura) e `UPDATE ... WHERE id = ? AND versao = ?`
(revisão), conferindo as linhas afetadas.

Os testes de concorrência são determinísticos:

- **Intercalação sem threads:** um repositório de teste executa a ação
  concorrente exatamente entre a leitura e a gravação da ação em curso, que é
  a janela da corrida. Assim a corrida é reproduzida sempre do mesmo jeito,
  para a abertura, para aprovar contra recusar e para escalar contra aprovar.
- **Disputa com threads reais:** oito threads largam juntas sobre o mesmo caso,
  50 rodadas. O teste confere só o que não depende do escalonamento: um caso
  aberto, e entre aprovações e recusas uma transição e sete conflitos.

### Fronteira entre contextos sem Spring Modulith

O layout hexagonal por camada continua. A fronteira entre os contextos é
verificada pelo `FronteiraDeCamadasTest`: `domain.regras`, `domain.score` e
`domain.decisao` não podem importar `domain.revisao`. A revisão depende da
decisão, nunca o contrário. Uma violação plantada de propósito quebrou o
teste nesta fase.

## Alternativas consideradas

- **Adotar Spring Modulith agora.** Daria verificação de módulos e eventos
  com registro de publicação. Exigiria reorganizar todos os pacotes por
  módulo, refazendo a estrutura das fases 0 a 2. A fronteira que importa já
  está separada e testada sem dependência nova. Rejeitado na aprovação do
  plano (opção B).
- **`AvaliarTransacao` abre o caso diretamente.** Um passo a menos, mas
  acopla a avaliação à revisão e inverte a direção da dependência entre os
  contextos.
- **Trava pessimista por caso (lock durante a decisão).** Também dá uma
  transição só. Mas segura a trava enquanto a decisão é calculada, e num banco
  vira `SELECT ... FOR UPDATE` com transação longa. A troca condicionada à
  versão não segura nada e falha cedo.
- **Repetir a revisão automaticamente após conflito.** Esconderia do revisor
  que outra pessoa decidiu antes. Escalar seguido de aprovar seria aceito sem
  que o segundo revisor visse a escalada.
- **Aprovar de novo um caso aprovado devolver sucesso (idempotência da
  ação).** Pareceria inofensivo, mas a segunda aprovação teria outro autor e
  outra justificativa, que não entrariam na trilha. O conflito explícito deixa
  claro que a ação não foi registrada.
- **Caso mutável com estado em campo.** Mais simples de escrever, mas
  permite mudar o estado sem deixar rastro. Com o caso imutável e o estado
  derivado da trilha, não existe estado sem registro.
- **Escalado sai da fila para uma fila de supervisores.** Pressupõe papéis
  que só existem na fase 4.
- **Reavaliação atualiza a decisão do caso.** O revisor poderia estar
  analisando um caso cujo conteúdo mudou por baixo. Fixar a decisão que abriu
  o caso torna a revisão auditável.

## Consequências

- Estado em memória, como nas fases anteriores: casos somem ao reiniciar.
- Os testes integrados usam `@DirtiesContext`, porque histórico, decisões e
  casos são estado do contexto Spring e não podem vazar de um teste para outro.
- Ainda sem HTTP. Quando a borda entrar, os três erros tipados já têm status
  definido: `ErroDeValidacao` → 400, `NaoEncontrado` → 404,
  `ErroDeConflito` → 409.
- A fase 4 vai restringir as ações por papel. Os ids de revisor nesta fase são
  só texto fictício (`revisor-demo-01`).
