# Como contribuir

## Fluxo

- Uma issue por vez. Cada fase do roteiro é uma issue com critérios de aceite.
- Branch a partir da `main` atualizada, no formato `issue-<número>-<resumo>`.
- PR referenciando a issue (`Refs #<número>`). O merge é feito após revisão.

## Commits

Seguimos [Conventional Commits](https://www.conventionalcommits.org/pt-br/v1.0.0/):

```
<tipo>(<escopo opcional>): <descrição no imperativo>
```

Tipos usados: `feat`, `fix`, `docs`, `test`, `build`, `ci`, `refactor`, `chore`.

Exemplos:

```
build: esqueleto Maven com Java 25 e Spring Boot 4.2
ci: workflow de build, testes, gate de cobertura e fumaça HTTP
docs(adr): ADR-000 com a tese e a stack
```

## Código

- Arquitetura hexagonal em `dev.eriksonwilliam.fraudguard`: `domain` (regras
  puras, sem framework e sem I/O), `application` (casos de uso e portas) e
  `infrastructure` (adapters). O `FronteiraDeCamadasTest` quebra o build se a
  direção das dependências for violada.
- Injeção por construtor, nunca por campo. `record` para DTO e objeto de valor.
- Relógio e gerador de ID entram por porta: as decisões precisam ser
  reproduzíveis em teste.
- Dinheiro em centavos (`long`), nunca ponto flutuante.
- Erro de domínio é tipado e mapeado para status HTTP na borda. Nenhum `catch`
  vazio.
- Gate de cobertura de 100% (linha e branch) na fase `verify`. Ramo
  inalcançável se resolve reescrevendo o código, não baixando o gate.

## Regras de risco e modelo de score

Versão publicada não se edita, nem de `src/main/resources/regras/conjunto-v<N>.json`
nem de `src/main/resources/score/modelo-v<N>.json`. Para mudar:

- **regra ou parâmetro:** criar `conjunto-v<N+1>.json`, acrescentar o SHA-256
  dele em `VersoesPublicadasTest.REGRAS_PUBLICADAS` e apontar
  `fraudguard.regras.versao-ativa` para a nova versão;
- **peso ou faixa:** criar `modelo-v<N+1>.json`, acrescentar o SHA-256 em
  `VersoesPublicadasTest.MODELOS_PUBLICADOS` e apontar
  `fraudguard.score.versao-ativa` para a nova versão.

Regra ativa sem peso no modelo impede a aplicação de subir. Detalhes no
[ADR-001](docs/adr/001-motor-de-regras.md) e no
[ADR-002](docs/adr/002-score-explicavel.md).

## Antes de abrir o PR

```bash
scripts/verificar.sh   # build limpo, testes, gate de cobertura e fumaça HTTP
```

## Dados

Nenhum dado real, pessoal ou de empregador entra no repositório. Todo dado é
fictício e gerado localmente; e-mail de exemplo só em domínio reservado
(`example.com`, `.test`, `.invalid`). Segredos nunca são versionados: as
senhas dos usuários da demonstração vêm de `FRAUDGUARD_SENHA_*`, e os testes e
a fumaça geram as suas a cada execução. O
`SemDadoRealTest` varre os arquivos versionáveis a cada build.
