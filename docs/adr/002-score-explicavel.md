# ADR-002 — Score de risco explicável por soma de pesos inteiros

- **Status:** aceito
- **Data:** 2026-12-13
- **Issue:** #3 (fase 2)

## Contexto

A fase 2 pede um score de risco a partir das regras da fase 1, com quatro
exigências:

- faixas e limiares documentados;
- a contribuição de cada regra para o score;
- uma explicação legível com os motivos principais;
- a garantia de que as contribuições somam o score, sem caixa-preta.

O mesmo insumo precisa produzir sempre o mesmo score e a mesma explicação.

## Decisão

### O score é a soma dos pesos das regras acionadas

Cada regra tem um **peso inteiro** (pelo menos 1). O score é a soma dos pesos
das regras que acionaram, na escala de 0 a 100. O modelo é recusado se os
pesos somarem mais que 100, então o score nunca passa do máximo e **não
existe teto**. A soma das contribuições é exatamente o score, e o construtor
de `Score` recusa qualquer valor diferente dessa soma.

Não há ponto flutuante: soma de inteiros dá o mesmo resultado em qualquer
máquina e em qualquer ordem. As contribuições são ordenadas da maior para a
menor, com empate em ordem de id da regra. Por isso a ordem em que as regras
acionaram não muda o score nem a explicação (testado com embaralhamento).

### Modelo de score versionado em arquivo próprio

Pesos e faixas ficam em `src/main/resources/score/modelo-v<N>.json`, separados
das regras; `fraudguard.score.versao-ativa` escolhe a versão.

- A v1 das regras continua intacta e carregável: um peso dentro dela exigiria
  uma v2 e tratamento especial da v1.
- Calibrar o score e mudar as regras são mudanças com ritmos diferentes.
- A decisão registra as **duas** versões (`versaoDasRegras` e
  `versaoDoModeloDeScore`): transação, histórico e as duas versões reproduzem
  a decisão por inteiro.

Na subida, o modelo ativo é conferido contra as regras ativas. A aplicação
não sobe se houver regra ativa sem peso ou peso de uma regra que não existe.
A imutabilidade das versões publicadas vale também para o modelo:
`VersoesPublicadasTest` (agora em `infrastructure`) guarda o SHA-256 de cada
`modelo-v<N>.json` em `MODELOS_PUBLICADOS`, ao lado de `REGRAS_PUBLICADAS`.

### Modelo v1

| Regra | Peso |
| --- | --- |
| `R01-valor-acima-do-limite` | 35 |
| `R02-velocidade` | 25 |
| `R04-pais-fora-do-habitual` | 20 |
| `R03-horario-atipico` | 10 |
| `R05-categoria-de-risco` | 10 |
| **Total** | **100** |

| Faixa | Score |
| --- | --- |
| BAIXO | 0 a 29 |
| MÉDIO | 30 a 59 |
| ALTO | 60 a 100 |

As faixas são fechadas nas duas pontas, cobrem de 0 a 100 em ordem, sem
buraco nem sobreposição, e cada faixa aparece uma vez só. O modelo valida tudo
isso.

Leitura dos pesos: valor alto sozinho já leva ao médio (35), e valor alto
com velocidade chega exatamente ao início do alto (35 + 25 = 60). Horário,
categoria, país novo e velocidade, cada um sozinho, ficam no baixo. Os valores são demonstrativos,
não calibrados contra dado real. A fase 3 decide se e como as faixas MÉDIO e
ALTO encaminham casos para revisão humana; este ADR não define isso.

### Explicação

Texto determinístico, montado só a partir das contribuições ordenadas:

```
Risco ALTO (75/100). Principais motivos: Valor acima do limite (+35),
País fora do habitual da conta (+20), Horário atípico (+10). Mais 1 motivo somando +10.
```

Cita pelo nome até três motivos e soma os demais. Assim o texto também fecha
a conta: a soma do que é citado e do que é somado é o score. Sem regra
acionada: `Risco BAIXO (0/100). Nenhuma regra acionada.` A lista completa,
com cada evidência, continua nas contribuições e na avaliação.

### Decisão como agregado próprio

`Decisao` (pacote `domain.decisao`) junta a `Avaliacao` da fase 1, a versão
do modelo e o `Score`. Ela recusa score cujas contribuições não sejam
exatamente as regras acionadas, o que garante score 0 se e somente se
`SEM_ALERTA`.

O desenho previsto no plano era pôr o score dentro de `Avaliacao`. Isso
criaria dependência cíclica entre `regras` e `score`, porque o score depende
das regras acionadas. Com o pacote próprio, `regras` não conhece `score`, e o
motor da fase 1 ficou intocado.

Mudanças que isso trouxe na fase 1:

- `TransacaoAvaliada` mudou para `domain.decisao` e ganhou versão do modelo,
  score e faixa.
- A porta `RegistroDeAvaliacoes` virou `RegistroDeDecisoes`.
- `AvaliarTransacao` devolve a `Decisao`.

## Alternativas consideradas

- **Média ponderada ou normalização (score = soma / soma máxima × 100).**
  Introduz divisão e arredondamento. O número passa a depender de regras que
  *não* acionaram, e a soma das contribuições deixa de bater com o score.
- **Soma com teto em 100.** Permite pesos maiores, mas quando o teto corta,
  parte das contribuições deixa de justificar o score. Isso fere o critério
  "contribuições somam o score".
- **Regressão logística ou outro modelo estatístico.** Exigiria dado de
  treino (não há dado real, por princípio). A explicação passaria a ser uma
  aproximação do modelo, não o próprio cálculo. Contradiz o ADR-000.
- **Pesos dentro do conjunto de regras (v2).** Uma versão só para
  reproduzir, mas a v1 não tem pesos e ficaria sem score, ou exigiria um peso
  padrão inventado. Rejeitado na aprovação do plano (opção A).
- **Explicação com todos os motivos por extenso.** Com cinco regras cabe,
  mas não escala. Três motivos nomeados mais o restante somado mantêm a
  explicação curta e ainda fecham a conta.

## Consequências

- Regra nova ativa exige peso num novo modelo de score antes de subir. A
  validação na subida impede esquecer.
- A soma dos pesos fica limitada a 100. Para dar mais peso a uma regra, é
  preciso tirar de outra. É intencional: o modelo inteiro cabe numa tabela.
- A leitura de JSON versionado foi extraída para `infrastructure.json.RecursoJson`
  e é compartilhada pelos leitores de regras e de score. As mensagens de erro
  do leitor de regras não mudaram.
- Spring Modulith e OpenAPI continuam adiados, conforme ADR-001: ainda não há
  segundo contexto de negócio nem endpoint HTTP de negócio.
