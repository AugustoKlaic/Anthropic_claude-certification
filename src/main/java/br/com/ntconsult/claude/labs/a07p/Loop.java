package br.com.ntconsult.claude.labs.a07p;

import static br.com.ntconsult.claude.labs.a07p.Faturei.MODELO;
import static br.com.ntconsult.claude.labs.a07p.Faturei.SYSTEM;
import static br.com.ntconsult.claude.labs.a07p.Faturei.TOOLS;

import com.anthropic.client.AnthropicClient;
import com.anthropic.models.beta.messages.BetaCacheControlEphemeral;
import com.anthropic.models.beta.messages.BetaCompactionIterationUsage;
import com.anthropic.models.beta.messages.BetaContentBlock;
import com.anthropic.models.beta.messages.BetaContentBlockParam;
import com.anthropic.models.beta.messages.BetaContextManagementConfig;
import com.anthropic.models.beta.messages.BetaMessage;
import com.anthropic.models.beta.messages.BetaMessageParam;
import com.anthropic.models.beta.messages.BetaTextBlockParam;
import com.anthropic.models.beta.messages.BetaToolResultBlockParam;
import com.anthropic.models.beta.messages.BetaToolUseBlock;
import com.anthropic.models.beta.messages.BetaUsage;
import com.anthropic.models.beta.messages.MessageCreateParams;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * O mesmo loop da aula 5, com três acréscimos para a aula 7:
 * <ol>
 *   <li>mede o contexto volta a volta (é isso que vira a curva da camada 1 do desenho);
 *   <li>aceita {@code context_management}, que é onde a poda e a compactação entram;
 *   <li>tem um teto de voltas, para um agente confuso não gastar a chave da equipe.
 * </ol>
 *
 * <p>Tudo passa por {@code client.beta().messages()}: {@code context_management} ainda é beta.
 */
public final class Loop {

    /** O que a API apagou nesta volta, quando a poda está ligada. */
    public record Editado(String tipo, long chamadas, long tokens) {}

    /** A iteração do resumo, quando a compactação está ligada: uma amostragem à parte. */
    public record Compactou(long entrada, long saida, long escrito, long lido) {}

    /**
     * Uma volta do loop.
     *
     * @param entrada o prompt inteiro desta volta. Com cache ligado, {@code usage.input_tokens} é só a parte
     *     depois do último breakpoint: o tamanho real é a soma dele com o que foi escrito e lido do cache.
     * @param editado nulo se a API não podou nada
     * @param compactou nulo se não houve compactação
     * @param temBloco o bloco {@code compaction} chegou NESTA volta. Ele não se repete nas seguintes:
     *     vai para o histórico e é de lá que a API o lê.
     * @param resumo o texto do bloco; nulo se o bloco veio com {@code content: null}
     */
    public record Volta(int n, long entrada, long saida, long cacheEscrito, long cacheLido, int chamadas,
            Editado editado, Compactou compactou, boolean temBloco, String resumo, String texto) {}

    /**
     * @param entradaTotal o que sai na fatura: a soma de TODA iteração de TODA volta
     * @param escritoTotal a parte da entrada escrita no cache (tem preço próprio)
     * @param lidoTotal a parte da entrada lida do cache (tem preço próprio)
     * @param contextoFinal o tamanho do contexto na última volta: um instantâneo, não uma soma
     */
    public record Corrida(List<Volta> voltas, long entradaTotal, long saidaTotal, long escritoTotal, long lidoTotal,
            long contextoFinal, BetaMessage resposta) {}

    /**
     * O que muda de um passo para outro.
     *
     * @param tamanho quantos itens tem cada evento da SEFAZ (infla o contexto)
     * @param contextManagement poda ou compactação; nulo = sem nada
     * @param betas cabeçalhos beta que o context_management exige
     * @param cache liga o prompt caching da aula 3: um breakpoint no fim do {@code system} (a recomendação
     *     da página Compaction) e outro, móvel, no último {@code tool_result} de cada volta. Sem o segundo
     *     não há o que cachear: no Sonnet 5 o mínimo é 1.024 tokens, e system mais as duas definições de
     *     tool não chegam lá.
     * @param aoAndar chamado a cada volta, para o passo imprimir a linha enquanto roda
     */
    public record Opcoes(String pergunta, int tamanho, BetaContextManagementConfig contextManagement,
            List<String> betas, boolean cache, int maxVoltas, Consumer<Volta> aoAndar) {

        public static Opcoes de(String pergunta, int tamanho, int maxVoltas) {
            return new Opcoes(pergunta, tamanho, null, List.of(), false, maxVoltas, v -> {});
        }

        public Opcoes comContextManagement(BetaContextManagementConfig cm, String beta) {
            return new Opcoes(pergunta, tamanho, cm, cm == null ? List.of() : List.of(beta), cache, maxVoltas, aoAndar);
        }

        public Opcoes comCache() {
            return new Opcoes(pergunta, tamanho, contextManagement, betas, true, maxVoltas, aoAndar);
        }

        public Opcoes aoAndar(Consumer<Volta> f) {
            return new Opcoes(pergunta, tamanho, contextManagement, betas, cache, maxVoltas, f);
        }
    }

    private Loop() {}

    public static Corrida rodar(AnthropicClient client, Opcoes o) {
        // O histórico é NOSSO: a poda e a compactação acontecem no servidor e não mexem neste array.
        List<BetaMessageParam> historico = new ArrayList<>();
        historico.add(BetaMessageParam.builder().role(BetaMessageParam.Role.USER).content(o.pergunta()).build());
        // Os tool_result da volta anterior. Só eles carregam o breakpoint, e só na hora de enviar.
        List<BetaToolResultBlockParam> pendentes = null;

        List<Volta> voltas = new ArrayList<>();
        long entradaTotal = 0;
        long saidaTotal = 0;
        long escritoTotal = 0;
        long lidoTotal = 0;
        BetaMessage r = client.beta().messages().create(pedido(o, historico, null));

        while (true) {
            Volta v = medir(voltas.size() + 1, r);
            voltas.add(v);
            o.aoAndar().accept(v);
            long extraEntrada = v.compactou() == null ? 0 : v.compactou().entrada();
            entradaTotal += v.entrada() + extraEntrada;
            saidaTotal += v.saida() + (v.compactou() == null ? 0 : v.compactou().saida());
            escritoTotal += v.cacheEscrito() + (v.compactou() == null ? 0 : v.compactou().escrito());
            lidoTotal += v.cacheLido() + (v.compactou() == null ? 0 : v.compactou().lido());

            if (!r.stopReason().map(s -> s.asString().equals("tool_use")).orElse(false)) {
                break;
            }
            if (voltas.size() >= o.maxVoltas()) {
                System.out.println("\n[parei no teto de " + o.maxVoltas() + " voltas]");
                break;
            }

            // Os resultados da volta anterior já foram enviados com o breakpoint; agora entram no
            // histórico sem ele. Assim o breakpoint ANDA: são 4 por pedido no máximo, e deixar um por
            // volta estouraria.
            if (pendentes != null) {
                historico.add(mensagemDeResultados(pendentes, false));
            }
            // A resposta volta inteira, inclusive o bloco `compaction`, quando houver.
            // É devolvê-lo que faz a API descartar o que veio antes dele.
            historico.add(r.toParam());
            List<BetaToolUseBlock> pedidas = r.content().stream().flatMap(b -> b.toolUse().stream()).toList();
            pendentes = pedidas.stream().map(b -> rodarUma(b, o.tamanho())).toList();
            r = client.beta().messages().create(pedido(o, historico, pendentes));
        }

        return new Corrida(voltas, entradaTotal, saidaTotal, escritoTotal, lidoTotal, voltas.get(voltas.size() - 1).entrada(), r);
    }

    /**
     * Monta o pedido. {@code pendentes} são os tool_result da volta anterior: vão no fim da conversa e,
     * com cache ligado, o último deles leva o breakpoint móvel.
     */
    private static MessageCreateParams pedido(Opcoes o, List<BetaMessageParam> historico, List<BetaToolResultBlockParam> pendentes) {
        MessageCreateParams.Builder b = MessageCreateParams.builder()
                .model(MODELO)
                .maxTokens(8000)
                .messages(historico);
        if (o.cache()) {
            b.systemOfBetaTextBlockParams(List.of(BetaTextBlockParam.builder()
                    .text(SYSTEM)
                    .cacheControl(BetaCacheControlEphemeral.builder().build())
                    .build()));
        } else {
            b.system(SYSTEM);
        }
        TOOLS.forEach(b::addTool);
        if (o.contextManagement() != null) {
            b.contextManagement(o.contextManagement());
        }
        o.betas().forEach(b::addBeta);
        if (pendentes != null) {
            b.addMessage(mensagemDeResultados(pendentes, o.cache()));
        }
        return b.build();
    }

    /** Um tool_result para cada tool_use, todos numa mensagem só, e nada antes deles. */
    private static BetaMessageParam mensagemDeResultados(List<BetaToolResultBlockParam> resultados, boolean marcarUltimo) {
        List<BetaContentBlockParam> blocos = new ArrayList<>();
        for (int i = 0; i < resultados.size(); i++) {
            BetaToolResultBlockParam r = resultados.get(i);
            if (marcarUltimo && i == resultados.size() - 1) {
                r = r.toBuilder().cacheControl(BetaCacheControlEphemeral.builder().build()).build();
            }
            blocos.add(BetaContentBlockParam.ofToolResult(r));
        }
        return BetaMessageParam.builder().role(BetaMessageParam.Role.USER).contentOfBetaContentBlockParams(blocos).build();
    }

    private static BetaToolResultBlockParam rodarUma(BetaToolUseBlock b, int tamanho) {
        BetaToolResultBlockParam.Builder r = BetaToolResultBlockParam.builder().toolUseId(b.id());
        try {
            r.content(Faturei.executar(b.name(), b._input(), tamanho));
        } catch (RuntimeException e) {
            // A exceção não derruba o loop: vira um tool_result com is_error e a mensagem.
            r.content(e.getMessage()).isError(true);
        }
        return r.build();
    }

    private static Volta medir(int n, BetaMessage r) {
        BetaUsage u = r.usage();
        long escrito = u.cacheCreationInputTokens().orElse(0L);
        long lido = u.cacheReadInputTokens().orElse(0L);
        String texto = r.content().stream().flatMap(b -> b.text().stream()).map(t -> t.text())
                .reduce("", (a, b) -> a.isEmpty() ? b : a + " " + b).replaceAll("\\s+", " ");
        if (texto.length() > 90) {
            texto = texto.substring(0, 90);
        }

        // Poda: a API diz o que apagou.
        Editado editado = r.contextManagement()
                .flatMap(cm -> cm.appliedEdits().stream().findFirst())
                .flatMap(e -> e.clearToolUses20250919())
                .map(e -> new Editado("clear_tool_uses_20250919", e.clearedToolUses(), e.clearedInputTokens()))
                .orElse(null);

        // Compactação: o topo do `usage` NÃO inclui a iteração do resumo. Ela está em `iterations`.
        // A iteração tem os mesmos campos de cache do topo: o que o resumo leu do histórico vem quase
        // todo em `cache_read_input_tokens`, e `input_tokens` sozinho é só a sobra.
        Compactou compactou = u.iterations()
                .flatMap(its -> its.stream().filter(BetaUsage.Iteration::isCompaction).findFirst())
                .map(BetaUsage.Iteration::asCompaction)
                .map(Loop::compactou)
                .orElse(null);

        // O bloco só aparece na resposta da volta que compactou. Guardar aqui, senão ele se perde:
        // da volta seguinte em diante ele vive no histórico, não na resposta.
        Optional<BetaContentBlock> bloco = r.content().stream().filter(BetaContentBlock::isCompaction).findFirst();
        String resumo = bloco.flatMap(b -> b.asCompaction().content()).orElse(null);

        return new Volta(n, u.inputTokens() + escrito + lido, u.outputTokens(), escrito, lido,
                (int) r.content().stream().filter(BetaContentBlock::isToolUse).count(),
                editado, compactou, bloco.isPresent(), resumo, texto);
    }

    private static Compactou compactou(BetaCompactionIterationUsage it) {
        return new Compactou(it.inputTokens() + it.cacheCreationInputTokens() + it.cacheReadInputTokens(),
                it.outputTokens(), it.cacheCreationInputTokens(), it.cacheReadInputTokens());
    }

    public static void tabela(Corrida c) {
        System.out.println("\nvolta  entrada  cache_escrito  cache_lido  saída  chamadas  o que a API editou");
        for (Volta v : c.voltas()) {
            String edit = v.editado() != null
                    ? v.editado().tipo() + " −" + v.editado().tokens() + " tokens (" + v.editado().chamadas() + " chamadas)"
                    : v.compactou() != null ? "compactou: " + v.compactou().entrada() + " de entrada no resumo" : "";
            System.out.println(String.format(Locale.ROOT, "%5d%9d%15d%12d%7d%10d  %s",
                    v.n(), v.entrada(), v.cacheEscrito(), v.cacheLido(), v.saida(), v.chamadas(), edit));
        }
        System.out.println("\ncontexto na última volta: " + c.contextoFinal() + " tokens");
        System.out.println("cobrado no total:         " + c.entradaTotal() + " de entrada + " + c.saidaTotal() + " de saída");
        if (c.escritoTotal() > 0 || c.lidoTotal() > 0) {
            System.out.println("  da entrada, do cache:    " + c.escritoTotal() + " escritos + " + c.lidoTotal() + " lidos");
        }
        System.out.println(String.format(Locale.ROOT, "custo aproximado:         US$ %.3f (Sonnet 5: $2/MTok entrada, $10/MTok saída; "
                + "cache: $2,50 escrita, $0,20 leitura)", custo(c)));
    }

    /**
     * Preço do Sonnet 5 conferido na página Pricing em 22/09/2026: entrada $2, escrita no cache de 5 min
     * $2,50 (1,25×), leitura do cache $0,20 (0,1×), saída $10, por MTok. A mesma conta do Precos do a03p.
     */
    public static double custo(Corrida c) {
        long semCache = c.entradaTotal() - c.escritoTotal() - c.lidoTotal();
        return (semCache * 2.0 + c.escritoTotal() * 2.5 + c.lidoTotal() * 0.2 + c.saidaTotal() * 10.0) / 1_000_000;
    }
}
