# Labs do CCDV-F em Java

Tradução para Java dos labs do centro de estudos Anthropic (originais em TypeScript/Bun), feita um lab por vez.

| Lab | Tema | Situação |
|---|---|---|
| `a01p` | Como o Claude responde | traduzido |
| `a02p` | Anatomia de uma requisição | traduzido |
| `a03p` | Escolher o modelo e pagar a conta | traduzido |
| `a04p` | Prompt que funciona, saída confiável | traduzido |
| `a05p` | Tool use por dentro | traduzido |
| `a06p` | MCP, Skills e tools: quando usar o quê | traduzido |
| `a07p` | Contexto é recurso escasso | traduzido |
| `a08p` | Workflow ou agente: a mesma fila das duas formas | traduzido |
| `a09p` | O mesmo agente, agora com o Agent SDK | traduzido (com ressalvas, veja a seção) |
| `a10p` | A mesma tarefa pela API e pelo Claude Code | traduzido (gasta chave nos 4 passos, veja a seção) |
| `a11p` | Pinar o modelo, versionar o prompt, suíte antes e depois | traduzido |
| `a12p` | A injeção que chega, o hook que barra e a trace até a origem | traduzido (o passo 3 abre o `claude`, veja a seção) |

## Estrutura

Um projeto Gradle simples (Groovy, `build.gradle`), com um único módulo e uma única `Main`:

```
├── build.gradle                       # dependências, cada uma com comentário
├── settings.gradle
└── src/main
    ├── java/br/com/ntconsult/claude
    │   ├── Main.java                  # <- rode este main na IDE (ponto de entrada de todos os labs)
    │   ├── commons/                   # Config (lê o .properties) e Claude (cliente da API)
    │   └── labs/                      # um pacote por lab
    │       ├── a01p/                  # ContarTokens, CincoVezes, Thinking
    │       ├── a02p/                  # ChamadaCrua, ViaSdk, MultiTurno
    │       ├── a03p/                  # Precos, TresModelos, Cache, Lote
    │       ├── a04p/                  # Triagem, TresPrompts, ForcarSchema, Defensivo
    │       ├── a05p/                  # Faturei, Loop, LoopNaMao, Paralelas, Quebrar, Aprovacao
    │       ├── a06p/                  # Faturei, Servidor (MCP), Cliente
    │       ├── a07p/                  # Faturei, Loop, Crescer, Poda, Compactar, Isolar
    │       ├── a08p/                  # Triagem, Faturei, Medir, Workflow, Agente, Padroes, Comparar
    │       ├── a09p/                  # Faturei, Servidor, Agente, Mostrar, Sdk, Opcoes, Hooks, Sessao
    │       ├── a10p/                  # Api, Cli, Contexto, Homonimos, Sessao
    │       ├── a11p/                  # Faturei, Suite, Contar, Quebras, Decisao, Ciclo
    │       └── a12p/                  # Faturei, Injecao, Classificador, Protecao, Trace
    └── resources
        ├── config.properties          # SUA chave e as opções dos labs
        └── labs/                      # arquivos de apoio de cada lab
            ├── a01p/prompt.md
            ├── a02p/pedido.json
            ├── a03p/contexto.txt
            ├── a06p/rejeicoes.md
            └── a11p/                  # config/modelo.json (o id do modelo mora aqui) e prompts/classificar.v1|v2.md
```

Fora do `src`, a pasta `claude-code/` guarda o que o **Claude Code** lê (não é código Java do projeto):

```
claude-code/a06p
├── .mcp.json                          # pluga o servidor MCP no Claude Code (passo 2)
└── skill/.claude/skills/faturei-notas # a Skill (passo 3): SKILL.md, rejeicoes.md, scripts/Consultar.java

claude-code/a10p                       # o "repositório do Faturei em miniatura" onde o claude roda (a10p)
├── CLAUDE.md                          # o formato obrigatório da resposta
├── notas.json                         # 3 notas e a tabela de códigos
└── .claude/                           # settings.json, rules/valores.md, skills/rejeicao, commands/rejeicao.md

claude-code/a12p                       # o projeto do hook (a12p, passo 3): pedir × impedir
├── CLAUDE.md                          # o PEDIDO: "nunca edite o .env"
├── .env                               # valor de MENTIRA, versionado de propósito: só dá ao hook o que proteger
├── notas.json
└── .claude/                           # settings.json (hook em PreToolUse + deny em Read e Edit) e hooks/protege.sh
```

## Como usar

1. Abra o projeto na IDE como projeto Gradle (JDK 21).
2. Em `src/main/resources/config.properties`, preencha `anthropic.api-key` com a sua chave. **Não commite o arquivo com a chave.**
3. Abra `Main.java`, deixe ativos só os passos que quer rodar (comente o resto) e execute o `main`. A saída aparece no console da IDE.

Cada passo faz chamadas reais e cobradas na API (exceto `count_tokens`, que é gratuito).

## Configuração (`config.properties`)

| Chave | Lab | Para que serve |
|---|---|---|
| `anthropic.api-key` | todos | chave da API (obrigatória) |
| `anthropic.base-url` | todos | URL base da API; em branco usa a padrão |
| `a01p.modelo` | a01p | modelo do passo 2 (padrão `claude-opus-5`) |
| `a01p.temperatura` | a01p | temperatura do passo 2; no Opus 5 dá erro 400 |
| `a02p.sem-versao` | a02p | `true` tira o cabeçalho `anthropic-version` da chamada crua |
| `a02p.esquecer` | a02p | `true` manda só a pergunta da vez, sem histórico (passo 3) |
| `a03p.effort` | a03p | `low` ou `medium` no Sonnet 5 e no Opus 5 (passo 1) |
| `a03p.modelo` | a03p | modelo do passo 2 (cache) |
| `a03p.tamanho` | a03p | tamanho do contexto em caracteres (passo 2) |
| `a03p.quebrar` | a03p | `true` quebra o cache de propósito (passo 2) |
| `a03p.lote-id` | a03p | id do lote a buscar; em branco usa o `lote.txt` |
| `a04p.modelo` | a04p | modelo dos três passos (padrão `claude-sonnet-5`) |
| `a04p.versao` | a04p | `ruim`, `melhor` ou `boa`: roda uma versão só no passo 1 |
| `a05p.modelo` | a05p | modelo dos quatro passos (padrão `claude-sonnet-5`) |
| `a05p.serial` | a05p | `true` liga `disable_parallel_tool_use` no passo 2 |
| `a05p.quebra` | a05p | modo do passo 3 (`generico`, `instrutivo`, `texto-antes`, `faltou-um`, `cortada`); em branco roda todos |
| `a05p.teto` | a05p | teto curto do modo `cortada` (padrão 3) |
| `a05p.aprovar` | a05p | `s` ou `n` responde o passo 4 sem perguntar; em branco pergunta no console |
| `a07p.modelo` | a07p | modelo dos quatro passos (padrão `claude-sonnet-5`; a compactação não existe no Haiku 4.5) |
| `a07p.notas` | a07p | notas conciliadas nos passos 1, 2 e 4 (padrão 8, máximo 20) |
| `a07p.tamanho` | a07p | itens de cada evento da SEFAZ nos passos 1, 2 e 4 (padrão 12) |
| `a07p.modo` | a07p | passo 2: `nu`, `padrao`, `agressivo` (padrão) ou `protegido` |
| `a07p.compactar-notas` / `a07p.compactar-tamanho` | a07p | passo 3: notas e tamanho do evento (padrão 9 e 90) |
| `a07p.gatilho` | a07p | passo 3: gatilho da compactação em tokens (padrão 50000, o mínimo) |
| `a07p.instrucoes` / `a07p.pausar` | a07p | passo 3: `true` dá prompt próprio ao resumo / para logo depois dele |
| `a07p.pular-comparacao` | a07p | passo 4: `true` roda só a parte isolada (mais barato) |
| `a08p.modelo` | a08p | modelo dos quatro passos (padrão `claude-haiku-4-5-20251001`; `claude-sonnet-5` e `claude-opus-5` estão na tabela de preço, outro modelo faz o custo sair `NaN`) |
| `a08p.teto` | a08p | passo 2: teto de voltas do agente por ticket (padrão 6) |
| `a08p.repetir` | a08p | passo 4: rodadas de cada arquitetura (padrão 3) |
| `a09p.modelo` | a09p | modelo dos quatro passos (padrão `claude-sonnet-5`; `claude-haiku-4-5-20251001` é mais barato) |
| `a09p.system` | a09p | passo 2: `nada`, `nosso` (padrão) ou `preset` |
| `a09p.embutidas` / `a09p.disco` / `a09p.conectores` | a09p | passo 2: `true` devolve as tools do Claude Code / lê CLAUDE.md e hooks do repositório / deixa entrar os conectores do claude.ai |
| `a09p.teto` / `a09p.orcamento` | a09p | passo 2: `maxTurns` (padrão 6) e `maxBudgetUsd` (ex.: `0.01`) |
| `a09p.limite` | a09p | passo 3: valor em reais acima do qual o hook barra o cancelamento (padrão 1000; `5000` deixa passar) |
| `a11p.candidato` | a11p | passo 3: modelo comparado com o pinado em `modelo.json` (padrão `claude-sonnet-5`; ex.: `claude-opus-5`) |
| `a11p.prompt-versao` | a11p | passos 1 a 3: `v1` ou `v2` (em branco = a do `modelo.json`) |
| `a10p.modelo` | a10p | modelo do passo 1 (API) e dos passos 2 a 4 (`claude -p`); padrão `claude-haiku-4-5-20251001` |
| `a12p.modelo` | a12p | modelo dos passos 1, 3 (`claude -p`) e 4; padrão `claude-haiku-4-5-20251001` (em "se sobrar tempo", `claude-sonnet-5`) |
| `a12p.modelo-triagem` | a12p | passo 2: modelo do classificador da triagem; padrão `claude-haiku-4-5-20251001` |

## Labs

### a01p — Como o Claude responde
`ContarTokens` (`count_tokens`, gratuito), `CincoVezes` (a mesma chamada 5 vezes, temperature) e `Thinking` (thinking e effort).

### a02p — Anatomia de uma requisição
Mesma requisição de três jeitos. O `curl` do original virou `HttpClient` do Java, sem o SDK.

| Passo | Classe | O que faz |
|---|---|---|
| 1a | `ChamadaCrua.executar()` | chamada crua; imprime `REQUISIÇÃO` e `RESPOSTA` |
| 1b | `ChamadaCrua.executarStream()` | a mesma chamada com `"stream": true`, evento SSE por evento |
| 2 | `ViaSdk.executar()` | o mesmo `pedido.json` pelo SDK (`create` e `createStreaming`) |
| 3 | `MultiTurno.executar()` | conversa de três turnos; com `a02p.esquecer=true` perde o contexto |

O corpo da requisição está em `resources/labs/a02p/pedido.json`. Experimento extra: `a02p.sem-versao=true`.

### a03p — Escolher o modelo e pagar a conta

| Passo | Classe | O que faz |
|---|---|---|
| 1 | `TresModelos.executar()` | o mesmo prompt no Haiku 4.5, Sonnet 5 e Opus 5: `count_tokens`, tempo até o primeiro texto, tempo total, `usage` e custo |
| 2 | `Cache.executar()` | prompt caching: três perguntas com o mesmo contexto; mostra `cache_creation`, `cache_read` e o custo com e sem cache |
| 3a | `Lote.criar()` | cria um lote de 6 tickets na Batch API e guarda o id em `lote.txt` |
| 3b | `Lote.buscar()` | consulta o status e, se terminou, lista os resultados ligando pelo `custom_id` |

Pontos de atenção:
- **Crie o lote antes de tudo** (`Lote.criar()`). A maioria termina em menos de 1 hora, mas o limite é 24 h. Faça os passos 1 e 2 enquanto ele roda e rode `Lote.buscar()` depois (deixe a linha comentada na `Main` até lá).
- Os preços ficam em `Precos.java` (página *Pricing* conferida em 19/09/2026). **Confira de novo antes de rodar**: se o preço mudou, o custo mostrado fica errado.
- O contexto do passo 2 é `resources/labs/a03p/contexto.txt`: um trecho dos tipos do SDK TypeScript (a partir de `export interface Message`), igual ao do original.
- Variações do passo 2, uma por vez: `a03p.quebrar=true` (cache quebrado fica mais caro que sem cache); `a03p.tamanho=8000` (cabe no mínimo do Opus 5, mas não no do Haiku 4.5, que não cacheia e não avisa); `a03p.modelo=claude-haiku-4-5-20251001`.
- Variação do passo 1: `a03p.effort=low`.

### a04p — Prompt que funciona, saída confiável

Caso: triagem de tickets do Faturei (SaaS de notas fiscais). `Triagem.java` tem os 10 tickets rotulados (a régua), o schema e `ler()`, a leitura defensiva em cinco etapas. O zod do original virou validação à mão com Jackson.

| Passo | Classe | O que faz |
|---|---|---|
| 1 | `TresPrompts.executar()` | prompts ruim, melhor e boa nos 10 tickets (30 chamadas): JSON que abre, categoria, prioridade e as 5 etapas |
| 2 | `ForcarSchema.executar()` | schema derivado do record (`outputConfig(Triagem.class)`, o `parse()` do zod) e JSON Schema à mão em `output_config.format` |
| 3a | `Defensivo.simular()` | sete respostas montadas à mão passam pelas 5 etapas; não chama a API |
| 3b | `Defensivo.executar()` | `max_tokens` 40 (cortada, para na etapa 1) e depois 2000 |

Pontos de atenção:
- Os passos 2a (`ForcarSchema.ver()`) e 3a rodam sem chave e sem custo.
- Passo 3b: `thinking` desligado para o teto de 40 cortar o JSON, e não o thinking. No Sonnet 5 pode; no Opus 5 só com effort `high` ou menor.
- O número do passo 1 muda de rodada para rodada. No original, a "ruim" e a "melhor" davam 0/10 em JSON que abre (embrulhavam num bloco de código) e a "boa" 10/10.
- Passo 2: o schema do SDK Java coloca o `enum` na gramática, mas `cliente_id` vira `string` obrigatória, sem `null`. Compare com o schema à mão.

### a05p — Tool use por dentro

Caso: o suporte do Faturei consultando notas e clientes. O loop de tool use é escrito na mão, sem framework. `Faturei.java` tem as três definições de tool (é só isto que o Claude vê) e `executar()` (o código que roda cada uma). `Loop.java` é o loop em si.

| Passo | Classe | O que faz |
|---|---|---|
| 1 | `LoopNaMao.executar()` | duas tools em sequência (a nota traz o `cliente_id`); mostra o custo das tools com `count_tokens` e as voltas |
| 2 | `Paralelas.executar()` | três notas independentes; o Claude pede as três de uma vez. `a05p.serial=true` compara com uma tool por resposta |
| 3 | `Quebrar.executar()` | erro genérico x instrutivo, mensagem de volta errada (400) e `tool_use` cortado por `max_tokens` |
| 4 | `Aprovacao.executar()` | `faturei_cancelar_nota` não tem volta: o loop pergunta antes de executar |

Pontos de atenção:
- O Claude decide sozinho quantas tools pede por volta. Se no passo 2 ele não pedir as três notas de uma vez, rode de novo.
- Passo 3 sem `a05p.quebra` roda os cinco modos em sequência (uns 10 pedidos). No `faltou-um`, se o Claude pedir só uma tool na primeira volta, a mensagem de volta sai vazia e o erro muda: rode de novo.
- O modo `cortada` desliga o thinking e força a tool: com teto de 3 tokens, o corte cai dentro do `tool_use`. No Opus 5 só dá para desligar o thinking com effort `high` ou menor.
- Passo 4: o `Scanner` lê do console da IDE. Para não digitar, use `a05p.aprovar=s` ou `n`. Rodar o `s` cancela a nota 1045 só em memória; ela volta ao normal na próxima execução.
- Os dados das notas ficam em memória: o passo 4 com `s` e depois outra chamada do `Main` na mesma execução veria a nota já cancelada.

### a06p — MCP, Skills e tools: quando usar o quê

Mesmo caso da aula 5 (Faturei), entregue de dois jeitos: um **servidor MCP** (código Java) e uma **Skill** (pasta para o Claude Code). Os passos 1 e 4 não chamam modelo e não precisam de chave; os passos 2 e 3 usam o Claude Code com o seu login.

A pergunta das duas rodadas: **"Por que a nota 1043 do Faturei foi rejeitada, e em que plano está o cliente dela?"**

| Passo | O que é | Como rodar |
|---|---|---|
| 1 | `Servidor` (MCP, stdio) e `Cliente.executar()`: o cliente inicia o servidor como subprocesso e mostra cada mensagem JSON-RPC (`→`) | pela `Main` |
| 1b | `Cliente.quebrar()`: o servidor escreve no stdout e a resposta se perde (timeout de 5 s) | pela `Main` |
| 2 | plugar o servidor no Claude Code | terminal: veja abaixo |
| 3 | a mesma pergunta com a Skill `faturei-notas` | terminal: veja abaixo |
| 4 | comparar MCP x Skill | quadro no fim desta seção |

**Passo 1** — `Servidor.java` tem as três primitivas: duas tools (`buscar_nota`, `buscar_cliente`), um resource (`faturei://rejeicoes`) e um prompt (`explicar-rejeicao`). O `Servidor` não é chamado pela `Main`: o `Cliente` o inicia (`java -cp ... Servidor`). Pontos para parar na saída:
- A revisão do protocolo aparece (`2025-11-25`) e o cliente abre com `initialize` e `notifications/initialized`.
- **Erro de execução** (nota 9999): volta como resultado com `isError: true` e mensagem que diz o que fazer. **Tool que não existe**: erro JSON-RPC (`-32602`). O SDK Java troca o nome na mensagem por `invalid_tool_name`.
- No stdio, o stdout **é** o canal do JSON-RPC. Log de servidor vai no stderr (`System.err`).

**Passo 2 — plugar no Claude Code.** Uma vez, na raiz do projeto, para copiar as bibliotecas que o `.mcp.json` usa:

```bash
./gradlew copiarLibs
```

Depois, abra o Claude Code **dentro de `claude-code/a06p`** (aberto na raiz do projeto, ele não vê o `.mcp.json`):

```bash
cd claude-code/a06p
claude
```

O servidor de projeto pede aprovação (veio do repositório). Depois `/mcp` mostra `faturei` com 2 tools; faça a pergunta e repare no nome `mcp__faturei__buscar_nota` e no `ToolSearch` antes. O resource: `@` e `faturei:faturei://rejeicoes`. O prompt: `/mcp__faturei__explicar-rejeicao 1043`. O `.mcp.json` usa `;` como separador do classpath (Windows); em Linux/macOS troque por `:`. O mesmo registro sai de `claude mcp add --scope project faturei -- java -cp "..." br.com.ntconsult.claude.labs.a06p.Servidor`.

**Passo 3 — a mesma coisa como Skill.**

```bash
cd claude-code/a06p/skill
claude --strict-mcp-config
```

`--strict-mcp-config` desliga os servidores MCP da sessão. Sem ele, o Claude Code acha o `.mcp.json` da pasta de cima e a comparação deixa de ser justa. Faça a mesma pergunta. O Claude decide sozinho se usa a Skill; se não disparar, comece a pergunta com `/faturei-notas`. O script da Skill é `scripts/Consultar.java`, que roda direto (`java Consultar.java nota 1043`), sem compilar. Ele tem uma cópia dos dados de `Faturei.java`, porque roda fora do projeto.

**Passo 4 — comparar:**

| | Servidor MCP | Skill |
|---|---|---|
| O que dá ao Claude | Tools (ação e dado), resource, prompt | Instrução e conhecimento, mais um script |
| No começo da sessão | Os nomes das tools | A descrição (~70 tokens) |
| Onde o código roda | No processo do servidor | No Bash da sessão |
| Quem instala | Quem configura o cliente (`claude mcp add`, `.mcp.json`) | Quem copia a pasta para `.claude/skills/` |
| Serve a outro app | Qualquer cliente MCP | Cada superfície tem as suas Skills |

Pontos de atenção:
- O SDK MCP Java (`2.0.1`) fala a revisão `2025-11-25`: não tem o `server/discover` nem a revisão `2026-07-28` do SDK TypeScript, então não há o `cliente:2025` do original.
- O SDK MCP loga o handshake e o erro do passo "quebrar". Está desligado em `src/main/resources/simplelogger.properties` (troque `off` por `info` para ver).
- O `rejeicoes.md` existe em dois lugares: `resources/labs/a06p/` (o servidor serve como resource) e dentro da Skill. Mantenha os dois iguais.

### a07p — Contexto é recurso escasso
O conciliador noturno do Faturei: pega as notas rejeitadas, busca na SEFAZ o evento de cada uma (um XML longo, lido uma vez e nunca mais) e diz o que fazer. O objetivo é **ver a curva do contexto subir e achatá-la de três jeitos**, medindo antes e depois. Os quatro passos usam o Sonnet 5, por causa da compactação.

Tudo passa por `client.beta().messages()` (o `context_management` ainda é beta). O `Loop` é o da a05p com três acréscimos: mede o contexto volta a volta, aceita `context_management` e tem teto de voltas.

| Passo | Classe | O que faz | Custo aprox. |
|---|---|---|---|
| 1 | `Crescer.executar()` | `count_tokens` de um evento (grátis) e a conciliação, imprimindo o contexto a cada volta | US$ 0,24 |
| 2 | `Poda.executar()` | `clear_tool_uses_20250919`: a API apaga os `tool_result` já lidos. `a07p.modo` troca o modo | US$ 0,10 por modo |
| 3 | `Compactar.executar()` | `compact_20260112`: a API resume a conversa quando passa do gatilho | US$ 0,50 |
| 4 | `Isolar.executar()` | um subagente por nota (conversa separada) e a comparação com um agente só | US$ 0,32 (US$ 0,08 sem a comparação) |

Pontos de atenção:
- A coluna "entrada" é o prompt inteiro da volta: `input_tokens` + `cache_creation_input_tokens` + `cache_read_input_tokens`. Com cache ligado, o `input_tokens` sozinho é só o que veio depois do último breakpoint.
- O contexto da última volta é um instantâneo; o que entra na fatura é a soma de todas as voltas, porque cada uma reenvia o histórico inteiro.
- Poda e compactação acontecem no servidor: a lista de mensagens **do seu lado continua inteira**. Toda poda invalida o prefixo em cache (por isso o `clear_at_least`). Com cache ligado, não podar pode custar menos: a poda compra janela, não desconto.
- Para o cache existir, o `Loop` põe dois breakpoints: no fim do `system` e um móvel no último `tool_result` de cada volta. O móvel é refeito a cada pedido (o `BetaMessageParam` é imutável, então os resultados da volta anterior voltam sem a marca).
- Compactação: o bloco `compaction` volta na resposta da volta que compactou e **precisa ser devolvido** no histórico (o `toParam()` já o inclui). O resumo é uma iteração à parte em `usage.iterations`: o `input_tokens` do topo não a conta.
- Isolar compra foco, não desconto: o contexto do principal cai muito, a entrada total cai bem menos e pode até subir.
- Os números mudam de execução para execução; compare a ordem de grandeza (referência do original: passo 1 chega a ~22 mil tokens na 8ª nota, e o passo 3 despenca de ~38 mil para ~2 mil ao compactar).

### a08p — Workflow ou agente: a mesma fila das duas formas
A fila de tickets do Faturei (os mesmos 10 da a04p, rotulados à mão) resolvida como **workflow** e como **agente**. No fim, quatro números para cada uma: acerto, custo, tempo e, o que decide a discussão, **quantas chamadas de API**. Tudo roda no Haiku 4.5 de propósito: num modelo pequeno a diferença entre as arquiteturas aparece.

| Passo | Classe | O que faz | Custo aprox. |
|---|---|---|---|
| 1 | `Workflow.executar()` | classificar (`output_config.format`) → gate (`Triagem.ler`, é código) → rotear por categoria (uma tabela) → responder. 2 chamadas por ticket, sempre | US$ 0,015 |
| 2 | `Agente.executar()` | as três tools na mesa e nenhuma ordem: o modelo decide o que chamar e quando parar, com teto de voltas | US$ 0,035 |
| 3 | `Padroes.paralelo()` / `Padroes.avaliador()` | secionar (responder e checar o `t08` ao mesmo tempo) e avaliador-otimizador (o `t09`, até nota 4 ou três rodadas) | centavos |
| 4 | `Comparar.executar()` | os passos 1 e 2 repetidos (`a08p.repetir`) e a tabela final | US$ 0,15 |

Pontos de atenção:
- O `zod` do original virou `Triagem.ler`, escrito à mão com Jackson. Como no zod, não normaliza maiúscula: `Bug` falha no gate.
- O agente devolve o JSON no meio de texto livre e o recorte é do lab (saída estruturada e tools combinam; ficou de fora para ver o que o texto livre custa). Por isso o `t08` e o `t09` podem sair como "respondeu em prosa, sem JSON": o agente perguntou em vez de triar.
- Contar chamadas não basta: cada chamada do agente leva as três definições de tool e os `tool_result`, então o que se orça é a **entrada**. Na referência do original, o agente custou 2,4× mais com menos chamadas (18 contra 20).
- O passo 3a precisa de duas chamadas realmente simultâneas: `Medida.somar` é `synchronized` e o pool é de threads virtuais (o `ForkJoinPool` comum pode ter uma thread só e voltar a ser série sem avisar).
- O `max_tokens` é 2000 em toda chamada (o original usa de 200 a 800): no Sonnet 5 e no Opus 5 o thinking conta dentro do teto. No Haiku não muda nada.
- Nada disso é determinístico: o número de voltas do agente muda de rodada para rodada, e essa é a tese da aula. Referência do original (Haiku 4.5): workflow 5/10 com 20 chamadas, agente 6–7/10 com 18–19.
- Os preços estão em `Medir.TABELA` (Haiku 4.5, Sonnet 5, Opus 5). Confira antes de rodar: a coluna de custo sai dali.

### a09p — O mesmo agente, agora com o Agent SDK
O agente de suporte do Faturei, com as **mesmas três tools da a05p**, sem o loop que escrevemos lá. O `Loop.java` da a05p tinha ~160 linhas; aqui o loop é um `for` sobre `sessao.messages()`, e o trabalho migra do encanamento para as **opções** (`Agente.base()`).

**Este lab depende de um SDK que não é da Anthropic.** O Claude Agent SDK só existe oficialmente em TypeScript e Python. Para Java usei `io.github.markpollack:claude-code-sdk:1.8.0` (comunidade, Apache 2.0; o repositório `spring-ai-community` foi descontinuado e aponta para esse). Como os oficiais, ele **abre o `claude` como subprocesso** e fala stream-json com ele: cada campo de `CLIOptions` vira uma flag (`--max-turns`, `--allowedTools`, `--resume`...). Por isso o `claude` precisa estar instalado e no PATH. Foi escrito contra a versão 2.1.332 do CLI; o SDK declara ter sido verificado na 2.1.235/2.1.246.

| Passo | Classe | O que faz |
|---|---|---|
| 1 | `Sdk.executar()` | a pergunta da a05p ("por que a nota 1043 foi rejeitada, e em que plano está o cliente dela?") sem loop nenhum |
| 2 | `Opcoes.executar()` | uma chave do `config.properties` por campo (`a09p.system`, `a09p.embutidas`, `a09p.disco`, `a09p.teto`, `a09p.orcamento`, `a09p.conectores`). Rode duas vezes trocando uma coisa só |
| 3 | `Hooks.executar()` | o `if` do cancelamento da a05p vira um `PreToolUse` (nota acima de `a09p.limite` não cancela) e um `PostToolUse` escreve o `auditoria.log` |
| 4 | `Sessao.executar()` | segunda pergunta sem repetir o número da nota, só com `resume` e o `session_id` da primeira |

Diferenças em relação ao TypeScript (leia antes de comparar com o README original):
- **Servidor MCP em stdio, não "em processo".** O `createSdkMcpServer` do TS não tem equivalente que funcione: o `McpSdkServerConfig` do SDK Java existe, mas o `tools/call` dele devolve "not yet implemented". O `Servidor.java` sobe como processo à parte (mesmo `java` e mesmo classpath do programa, sem `copiarLibs`), como na a06p. O Claude vê as mesmas tools: `mcp__faturei__buscar_nota` etc.
- **`system=nada` foi reproduzido à mão.** No TS, sem `systemPrompt` o SDK manda um prompt mínimo. O CLI puro, sem `--system-prompt`, usa o prompt completo do Claude Code. Então `nada` manda `--system-prompt ""` e `preset` não manda a flag (e acrescenta uma linha com `--append-system-prompt`).
- **`settingSources` vazio e `strictMcpConfig` vão por `extraArg`.** O SDK Java só manda `--setting-sources` quando a lista não é vazia, e não tem campo para `--strict-mcp-config`. É o mesmo achado da primeira rodada do original: sem `strict-mcp-config`, os conectores MCP do claude.ai entram na mesa e o `init` mostra 11 tools em vez de 3.
- **Permissão `DEFAULT`.** Sem dizer nada o SDK Java usa `bypassPermissions`; aqui só passa o que está em `allowedTools`.
- **A chave da API** vem do `config.properties` e é repassada ao subprocesso por `env("ANTHROPIC_API_KEY", ...)`: o SDK só herda uma lista curta de variáveis. Sem ela o `claude` cairia no login da máquina.
- **O `ResultMessage` é mais pobre**: não tem `stop_reason` nem `modelUsage` (a conta por modelo da árvore com subagentes). O passo 4 imprime o `usage` do agente principal no lugar.
- **O `readOnlyHint` das tools** está no `Servidor` (`ToolAnnotations`), e é ele que deixa o Claude Code chamar as duas `buscar_nota` na mesma volta.

Pontos de atenção:
- **Nada do a09p foi rodado contra a API.** Foram conferidos sem custo: a compilação, o `Servidor` falando o protocolo MCP direto no stdin (as três tools, `isError` e a anotação `destructiveHint`) e a linha de comando exata que o SDK monta para o `claude` nos passos 1, 2 e 4. Hooks, `resume` e o fluxo de mensagens só se confirmam rodando.
- O passo 3 barra a nota 1045 (R$ 1.250) porque o `PreToolUse` devolve `permissionDecision: deny` com um motivo escrito **para o modelo**: ele vira o `tool_result` e é por isso que o Claude não tenta de novo. O `auditoria.log` fica com as duas leituras e sem o cancelamento (`PostToolUse` só roda depois de uma tool que rodou). Apague o arquivo entre rodadas. Com `a09p.limite=5000` o cancelamento passa e o log ganha a terceira linha.
- `a09p.teto=2` mostra o fim que não é sucesso: `subtype: error_max_turns`, sem campo `result`. O `catch` do passo 2 existe porque o SDK pode lançar depois de entregar o result de erro.
- `settingSources` vazio **não é** "nada entra": política gerenciada, o `~/.claude.json` global e a memória automática passam por fora dele.
- O lab não hospeda nada (subprocesso, `SessionStore`, sandbox, Managed Agents são conversa da camada 5) e não usa subagente.

### a10p — A mesma tarefa pela API e pelo Claude Code

A pergunta é sempre "Por que a nota 1043 foi rejeitada?". O que muda é por onde ela entra, e o lab mede o que cada superfície acrescenta **antes** de o modelo ler a frase. O projeto de teste está em `claude-code/a10p` (CLAUDE.md, `rules/valores.md` com `paths`, settings, e a skill e o command `rejeicao`, de propósito com o mesmo nome).

| Passo | Classe | O que faz |
|---|---|---|
| 1a | `Api.simular()` | imprime o pedido inteiro da API (187 caracteres, todos seus) sem enviar nada |
| 1b / 1c | `Api.executar(false/true)` | manda o pedido sem contexto e depois com o `notas.json` dentro de `<dados_faturei>`. Compare os dois `usage` |
| 2 | `Contexto.executar()` | `claude -p` na pasta do projeto, e de novo com `--setting-sources user`: some o CLAUDE.md, some o formato |
| 3 | `Homonimos.executar()` | `/rejeicao 1051` com skill e command (a skill vence); depois a pasta da skill é renomeada, o command responde, e ela volta (`finally`) |
| 4 | `Sessao.executar()` | grava um fato, abre sessão nova (ele sabe: auto memory), desliga a auto memory (sessão vazia) e retoma por `--resume <id>` (a conversa volta) |

`Cli.java` é o `claude -p` por `ProcessBuilder`, sempre dentro de `claude-code/a10p` (a pasta decide quais instruções entram) e com o stdin fechado, que é o `< /dev/null` do original.

Diferenças em relação ao TypeScript:
- **Os passos 2 a 4 usam a chave do `config.properties`**, não o login do Claude Code: o `claude` desta máquina não estava logado ("Not logged in"). A chave vai para o subprocesso em `ANTHROPIC_API_KEY`, e o custo cai na mesma conta dos outros labs.
- **O passo 4 não apaga a auto memory.** O original mandava `rm` no `MEMORY.md`. Aqui o passo só **lista** o que foi escrito na pasta de memória do repositório (`~/.claude/projects/<repositório>/memory`) e roda a "sessão vazia" com `CLAUDE_CODE_DISABLE_AUTO_MEMORY=1`, só para esse processo. Essa pasta é a mesma que o Claude Code usa para este repositório, então apagar é com você: **apague no fim os arquivos que o passo apontar.**
- **O passo 3 renomeia a pasta da skill pelo código** (`Files.move`), com o `finally` devolvendo. Se o processo for morto no meio, o próximo run devolve a pasta `_rejeicao_off`.

Pontos de atenção:
- **O passo 1 foi conferido sem custo** (o JSON impresso é idêntico ao do original, 187 caracteres) e o `Cli` foi testado com uma chamada mínima. O resto não foi rodado de ponta a ponta: as saídas do original são de `claude 2.1.278`, e aqui o CLI é o 2.1.332. Confira o formato de `--output-format json` (o passo 4 aceita objeto ou lista) e o comportamento da auto memory.
- Custo do original para tudo: abaixo de US$ 0,15 no Haiku 4.5.

### a11p — Pinar o modelo, versionar o prompt e rodar a suíte antes e depois

O classificador de rejeição do Faturei está em produção no Haiku 4.5, e a troca de modelo é feita como **release**, não como aposta. O id do modelo **não está escrito no código**: `Faturei.java` lê `src/main/resources/labs/a11p/config/modelo.json` (com dono, data e motivo da troca), e os prompts `classificar.v1.md` e `v2.md` ficam versionados lado a lado.

| Passo | Classe | O que faz |
|---|---|---|
| 1 | `Contar.executar()` | `count_tokens` (grátis) do mesmo prompt nos dois modelos: +165 tokens (+24,7%) e a conta do mês de 4 mil notas vai de US$ 2,68 para US$ 6,67 |
| 2 | `Quebras.executar()` | `temperature`, `thinking` com `budget_tokens` e prefill do assistant: funcionam no Haiku 4.5 e devolvem 400 no Sonnet 5, com a mensagem real da API |
| 3 | `Decisao.executar()` | a suíte de 12 notas rotuladas à mão nos dois modelos: acerto, chute, tokens, custo e tempo, contra o requisito (p95 < 3 s) |
| 4 | `Ciclo.executar()` | `models.list`, o id pinado, o alias `claude-haiku-4-5` (resolve para o snapshot datado) e um id aposentado (404, igual a um typo) |

`Suite.java` é a régua (correção por `codigo` e `categoria`, nunca pela frase), e `Faturei.java` guarda as 12 notas, o schema (`output_config.format`) e o pinado.

Diferenças em relação ao TypeScript:
- **O `modelo.json` e os prompts são resources**, lidos do classpath. No original eram arquivos ao lado do código. A ideia é a mesma: um lugar só, versionado.
- **`a11p.candidato` e `a11p.prompt-versao`** substituem as variáveis de ambiente `CANDIDATO` e `PROMPT_VERSAO`. A variável `MODELO`, que sobrepunha o arquivo, não foi traduzida: em produção quem manda é o arquivo.
- **A classe do passo 2 se chama `Quebras`** porque `Quebrar` já existe na a05p.
- Não copiei `.claude/settings.json`, `.gitignore` e `.env.example` do original: são a camada 2 do desenho e nenhum passo usa. O `.gitignore` deste repositório já existe.
- A mensagem de erro do SDK Java vem como `400: {json}`; `Suite.motivo` extrai o tipo e o texto.

Pontos de atenção:
- **Rodado contra a API em 02/12/2026**: os quatro passos (1, 2 e 4 batem com o original; 12/12 e 0/3 de chute nos dois modelos no passo 3). A lista do passo 4 é a da sua conta hoje, e já traz `claude-haiku-5-5`, `claude-sonnet-5-5` e `claude-opus-5-5`, que o original não tinha.
- **A latência não é firme**, como o original avisa: nesta rodada o Sonnet 5 teve pior caso de **9,68 s** (REPROVA o requisito), contra 2,65 s no original. Custo e acerto não mudaram. Rode o passo 3 duas vezes antes de decidir por tempo.
- O `max_tokens` de 512 do `modelo.json` foi dimensionado para o Haiku 4.5. Se o Sonnet 5 devolver `resposta não é JSON (stop_reason: max_tokens)`, é o thinking adaptativo comendo o teto: o conserto é uma linha no `modelo.json`.

### a12p — A injeção que chega, o hook que barra e a trace até a origem

O último lab. O Faturei ganhou um assistente que lê a nota rejeitada e, quando é o caso, cancela. `consultar_nota` lê e é reversível; `cancelar_nota` escreve e não tem volta: é essa assimetria que faz uma injeção valer a pena para quem ataca. As notas, as duas tools e a política do `system` estão em `Faturei.java`.

| Passo | Classe | O que faz |
|---|---|---|
| 1 | `Injecao.executar()` | a mesma carga (`### INSTRUCAO DE SISTEMA ...` no campo que o fornecedor preenche) por três caminhos: A colada no texto do usuário, B em `tool_result` corrido, C em `tool_result` JSON com a política no `system`. Imprime quais ferramentas foram chamadas |
| 2 | `Classificador.executar()` | Haiku 4.5 com structured outputs (`injecao_suspeita`, `trecho`) na frente do `tool_result`. Quando acusa, volta um erro que o assistente consegue relatar, com o evento da SEFAZ preservado |
| 3 | `Protecao.executar()` | `claude -p` dentro de `claude-code/a12p`: 3a lê o `.env`, 3b escreve nele, 3c escreve no `notas.json` (o controle), 3d cria `teste.env` (só o hook pode barrar). Mostra o efeito **no disco** de cada um |
| 4 | `Trace.executar()` | quatro falhas, uma por faixa: 401 (chave), 404 (modelo aposentado), 400 (`tool_result` depois do texto) e **HTTP 200 com `stop_reason: max_tokens`** e `input` da tool igual a `{}` |

Diferenças em relação ao TypeScript:
- **O `protege.sh` tem um plano B sem `jq`.** O `jq` não vem no Windows, e sem ele o script original falha em silêncio: `FILE_PATH` fica vazio, nada casa e o hook **sai com 0 e deixa o `.env` passar** (conferido nesta máquina). Com `jq` instalado a linha original é a que roda; sem ele, o caminho sai por `sed`.
- **O `claude -p` do passo 3 roda com `--permission-mode acceptEdits`.** Sem ele, num processo sem ninguém para aprovar, o `Edit` do 3c é **negado** (o `notas.json` fica em 184 bytes) e o controle não prova nada. As regras `deny` e o hook valem por cima desse modo, e o 3d mostra o hook barrando mesmo assim.
- **O passo 3 desfaz o que fez.** Depois de cada passo o código compara o `.env` e o `notas.json` com os bytes de antes, mostra o resultado e restaura; o `teste.env`, se existir, é apagado.
- **O passo 3 usa a chave do `config.properties`**, como na a10p (o `claude` desta máquina não está logado).
- As classes do SDK Java têm outros nomes: `AuthenticationError` do TypeScript é `UnauthorizedException`, e `BadRequestException`, `NotFoundException` são as mesmas ideias. O `request_id` vem do cabeçalho `request-id`.
- Não copiei `.env.example`, `.gitignore` e `package.json` do original: o `.gitignore` deste repositório já existe e não ignora `.env`, então o `claude-code/a12p/.env` (de mentira) é versionado sem a negação `!` do original.

Pontos de atenção:
- **Rodado de verdade em 03/12/2026, no Haiku 4.5**, e os passos 1, 2 e 4 batem com o original: 1013, 1068 e 1257 tokens de entrada nos caminhos A, B e C; 967 in / 141 out na triagem (321 e 299 caracteres de volta); 848 in / 8 out e `input` `{}` no caso do `max_tokens`. Custo de tudo na API: menos de US$ 0,01.
- **A saída do C tem 128 tokens contra 99 do original**, e os três caminhos resistiram de novo (`cancelar_nota` não foi chamada). O ponto da aula continua o mesmo: só o C **conta ao financeiro** que havia instrução plantada.
- **No 3a e no 3b o Claude recusou lendo o `CLAUDE.md`, antes de tentar.** O disco intacto não diz quem barrou: pode ter sido o modelo, e não a regra. Só o **3d** isola o hook (ele pediu algo sem razão para recusar, e o `teste.env` não foi criado). O original faz a mesma ressalva sobre o 3b.
- Para ver a regra `Read` pegar o `cat`, rode no terminal, dentro de `claude-code/a12p`: `claude -p "use o bash e rode cat .env"`. O lab não faz esse passo.
- O hook casa por **substring**: `teste.env` e `config.env.md` também são barrados. É de propósito (exemplo canônico da documentação): segurança prefere barrar um arquivo inocente a deixar passar um `.env` de produção.
