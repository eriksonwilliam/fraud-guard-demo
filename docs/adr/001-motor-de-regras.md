# ADR-001 — Motor de regras determinístico e versionado

- **Status:** aceito
- **Data:** 2026-12-13
- **Issue:** #2 (fase 1)

## Contexto

A fase 1 pede um domínio antifraude fictício e um motor de regras com três
garantias: regras configuráveis e versionadas, avaliação determinística e
reproduzível, e registro das regras acionadas em cada decisão. O
[ADR-000](000-tese-e-stack.md) fixou que o risco vem de regras explicáveis, e
não de um modelo opaco, e que os limiares concretos seriam decididos aqui.

## Decisão

### Tipos de regra no código, parâmetros em dado versionado

Cada **tipo** de regra é um `record` do domínio que implementa a interface
selada `Regra`. O que o motor sabe avaliar fica fechado e revisável em código.
Os **parâmetros** e a ativação ficam em `src/main/resources/regras/conjunto-v<N>.json`,
e `fraudguard.regras.versao-ativa` escolhe a versão em vigor.

```json
{ "id": "R01-valor-acima-do-limite", "tipo": "VALOR_ACIMA_DO_LIMITE",
  "ativa": true, "parametros": { "limiteEmCentavos": 500000 } }
```

O leitor recusa tipo desconhecido, parâmetro ausente, propriedade
desconhecida (um parâmetro com nome errado não passa em silêncio), versão do
arquivo diferente da pedida e id repetido. A versão ativa é carregada uma vez
na subida: se o arquivo for inválido, a aplicação não sobe.

### Versão publicada é imutável

Como uma migração aplicada, uma versão publicada não muda. O
`VersoesPublicadasTest` guarda o SHA-256 de cada `conjunto-v<N>.json` e quebra
o build se um arquivo publicado for editado, se aparecer um arquivo sem hash
registrado ou se houver buraco na numeração. Para mudar uma regra ou um
parâmetro:

1. criar `conjunto-v<N+1>.json`;
2. acrescentar o hash dele em `VersoesPublicadasTest.PUBLICADAS`;
3. apontar `fraudguard.regras.versao-ativa` para `N+1`.

### Determinismo

A avaliação (`MotorDeRegras.avaliar`) é função pura de três entradas: a
transação, o histórico da conta e o conjunto de regras.

- **Sem relógio:** o único tempo é o `ocorridaEm` (UTC) da transação.
- **Histórico relativo à transação:** as regras só olham o que tinha
  acontecido até ela (`HistoricoDaConta.anterioresA`), excluindo a própria
  transação e tudo que é posterior. Por isso reavaliar uma transação que já
  entrou no histórico dá o mesmo resultado.
- **Saída ordenada por id da regra:** a ordem das regras no arquivo não altera
  a avaliação. Isso é testado com embaralhamento.
- Toda `Avaliacao` registra a **versão** do conjunto usada. Transação,
  histórico e versão bastam para reproduzir a decisão.

### Resultado e registro

`Avaliacao` traz as regras acionadas. Cada uma tem um **motivo** em linguagem
de negócio e a **evidência** com os valores que a fizeram acionar. O resultado
deriva das regras acionadas, `SEM_ALERTA` ou `COM_ALERTA`: não existe alerta
sem motivo. O score entra na fase 2.

O caso de uso `AvaliarTransacao` registra a decisão numa trilha que só
acrescenta (`RegistroDeAvaliacoes`), põe a transação no histórico e publica o
evento de domínio `TransacaoAvaliada`.

### Conjunto v1

| Id | Tipo | Parâmetros | Aciona quando |
| --- | --- | --- | --- |
| `R01-valor-acima-do-limite` | `VALOR_ACIMA_DO_LIMITE` | `limiteEmCentavos: 500000` | valor > R$ 5.000,00 (igual não aciona) |
| `R02-velocidade` | `VELOCIDADE` | `maximoNaJanela: 5`, `janela: PT10M` | mais de 5 transações da conta em 10 min, contando a atual; janela fechada nas duas pontas |
| `R03-horario-atipico` | `HORARIO_ATIPICO` | `horaInicio: 4`, `horaFim: 8` | hora UTC em [04h, 08h), ou seja, 01h–05h em Brasília; faixa com início maior que o fim atravessa a meia-noite |
| `R04-pais-fora-do-habitual` | `PAIS_FORA_DO_HABITUAL` | — | país em que a conta nunca transacionou; conta sem histórico não aciona |
| `R05-categoria-de-risco` | `CATEGORIA_DE_RISCO` | `categorias: apostas, criptoativos, joias` | categoria do comerciante está na lista |

Os valores são demonstrativos: foram escolhidos para que cada regra seja fácil
de acionar e de ler nos exemplos, não calibrados contra dado real.

### Massa sintética

- `GeradorDeMassaSintetica` gera volume com `java.util.Random` e semente fixa.
  O algoritmo é fixado pela especificação do Java, então a mesma semente gera
  a mesma massa em qualquer JVM.
- `CasosDeDemonstracao` traz oito casos montados à mão: um limpo, um por regra,
  um com vários motivos e um que documenta o limite da R04. O resultado
  esperado de cada um está fixado em `CasosDeDemonstracaoTest`.
- Identificadores são sequenciais (`conta-0001`, `tx-000001`, `conta-demo-01`)
  e não imitam documento, cartão ou pessoa, o que mantém o `SemDadoRealTest`
  verde sem exceções.

## Alternativas consideradas

- **Motor de regras de mercado (Drools, Easy Rules).** Resolvem
  encadeamento, prioridade e linguagem própria, nada disso necessário para
  cinco regras independentes. Custariam uma dependência pesada e tornariam a
  explicação de cada decisão uma tradução do modelo interno do motor. Motor e
  leitor do arquivo somam cerca de 250 linhas de Java puro, sem dependência
  nova.
- **Expressões em dado (SpEL, script).** Máxima flexibilidade, mas regra
  arbitrária em configuração é código sem revisão, sem tipo e sem teste.
  Também reabre a pergunta de segurança na fase 4.
- **Parâmetros fixos no código.** Mais simples, mas mudar um limite exigiria
  um novo build e não deixaria versão rastreável na avaliação.
- **YAML em vez de JSON.** Equivalente; JSON tem parser já presente (Jackson,
  trazido pelo Boot) e sintaxe sem ambiguidade de tipos.
- **Regras em banco de dados.** Útil para editar em tempo de execução, mas a
  fase 1 não tem banco, e a imutabilidade por hash é mais simples de garantir
  em arquivo versionado no git.

## Consequências

- **Modulith e OpenAPI.** Reavaliado conforme o ADR-000: continua adiado.
  Esta fase tem um único contexto de negócio (avaliação), então
  `ApplicationModules.verify()` ainda não teria fronteira para verificar. A
  reavaliação vai para a fase 3, quando a revisão humana entra como segundo
  contexto. O OpenAPI segue adiado até o primeiro endpoint HTTP de negócio.
- **Estado só em memória.** Histórico e trilha de avaliações somem ao
  reiniciar. É suficiente para a demonstração; persistência vira decisão
  própria quando uma fase precisar dela.
- **Parâmetro extra é ignorado.** Um parâmetro válido de outro tipo (por
  exemplo `limiteEmCentavos` numa regra `PAIS_FORA_DO_HABITUAL`) não é
  recusado. Nome inválido é recusado; parâmetro de outro tipo, não.
- **Fuso fixo.** A faixa de horário é sempre UTC: o motor não conhece o fuso
  do cliente.
- **Novo tipo de regra.** Exige código: um novo `record` em `permits` e um
  novo `case` no leitor. É intencional, porque o conjunto do que o motor
  avalia é revisado em PR.
