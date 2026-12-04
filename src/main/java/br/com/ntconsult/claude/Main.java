package br.com.ntconsult.claude;

import br.com.ntconsult.claude.labs.a01p.CincoVezes;
import br.com.ntconsult.claude.labs.a01p.ContarTokens;
import br.com.ntconsult.claude.labs.a01p.Thinking;
import br.com.ntconsult.claude.labs.a02p.ChamadaCrua;
import br.com.ntconsult.claude.labs.a02p.MultiTurno;
import br.com.ntconsult.claude.labs.a02p.ViaSdk;
import br.com.ntconsult.claude.labs.a03p.Cache;
import br.com.ntconsult.claude.labs.a03p.Lote;
import br.com.ntconsult.claude.labs.a03p.TresModelos;
import br.com.ntconsult.claude.labs.a04p.Defensivo;
import br.com.ntconsult.claude.labs.a04p.ForcarSchema;
import br.com.ntconsult.claude.labs.a04p.TresPrompts;
import br.com.ntconsult.claude.labs.a05p.Aprovacao;
import br.com.ntconsult.claude.labs.a05p.LoopNaMao;
import br.com.ntconsult.claude.labs.a05p.Paralelas;
import br.com.ntconsult.claude.labs.a05p.Quebrar;
import br.com.ntconsult.claude.labs.a06p.Cliente;
import br.com.ntconsult.claude.labs.a07p.Compactar;
import br.com.ntconsult.claude.labs.a07p.Crescer;
import br.com.ntconsult.claude.labs.a07p.Isolar;
import br.com.ntconsult.claude.labs.a07p.Poda;
import br.com.ntconsult.claude.labs.a08p.Agente;
import br.com.ntconsult.claude.labs.a08p.Comparar;
import br.com.ntconsult.claude.labs.a08p.Padroes;
import br.com.ntconsult.claude.labs.a08p.Workflow;
import br.com.ntconsult.claude.labs.a09p.Hooks;
import br.com.ntconsult.claude.labs.a09p.Opcoes;
import br.com.ntconsult.claude.labs.a09p.Sdk;
import br.com.ntconsult.claude.labs.a10p.Api;
import br.com.ntconsult.claude.labs.a10p.Contexto;
import br.com.ntconsult.claude.labs.a10p.Homonimos;
import br.com.ntconsult.claude.labs.a11p.Ciclo;
import br.com.ntconsult.claude.labs.a11p.Contar;
import br.com.ntconsult.claude.labs.a11p.Decisao;
import br.com.ntconsult.claude.labs.a11p.Quebras;
import br.com.ntconsult.claude.labs.a12p.Classificador;
import br.com.ntconsult.claude.labs.a12p.Injecao;
import br.com.ntconsult.claude.labs.a12p.Protecao;
import br.com.ntconsult.claude.labs.a12p.Trace;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

/**
 * Ponto de entrada único de todos os labs. Rode este main na IDE.
 *
 * <p>Deixe ativo só o que quer executar e comente o resto: cada passo faz chamadas reais
 * (e cobradas, exceto a contagem de tokens) na API.
 */
public class Main {

    public static void main(String[] args) throws Exception {
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8));
        System.setErr(new PrintStream(new FileOutputStream(FileDescriptor.err), true, StandardCharsets.UTF_8));

        // ===== Lab a01p — Como o Claude responde =====
        passo("a01p - passo 1: contar tokens (gratuito)");
        ContarTokens.executar();

        passo("a01p - passo 2: a mesma chamada cinco vezes");
        CincoVezes.executar();

        passo("a01p - passo 3: thinking e effort");
        Thinking.executar();

        // ===== Lab a02p — Anatomia de uma requisição =====
        passo("a02p - passo 1a: a chamada crua (sem SDK)");
        ChamadaCrua.executar();

        passo("a02p - passo 1b: os eventos do streaming (sem SDK)");
        ChamadaCrua.executarStream();

        passo("a02p - passo 2: o mesmo pedido pelo SDK");
        ViaSdk.executar();

        passo("a02p - passo 3: conversa de três turnos montada à mão");
        MultiTurno.executar();

        // ===== Lab a03p — Escolher o modelo e pagar a conta =====
        passo("a03p - passo 3a: criar o lote (Batch API)");
        Lote.criar();
        passo("a03p - passo 3b: buscar os resultados do lote");
        Lote.buscar();

        passo("a03p - passo 1: o mesmo prompt nos três modelos");
        TresModelos.executar();

        passo("a03p - passo 2: prompt caching");
        Cache.executar();

        //===== Lab a04p — Prompt que funciona, saída confiável =====
        passo("a04p - passo 1: três prompts, dez tickets (30 chamadas)");
        TresPrompts.executar();

        passo("a04p - passo 2: forçar o schema");
        ForcarSchema.executar();

        passo("a04p - passo 3a: parse defensivo, simulado (sem API)");
        Defensivo.simular();

        passo("a04p - passo 3b: parse defensivo, resposta cortada de verdade");
        Defensivo.executar();

        //===== Lab a05p — Tool use por dentro =====
        passo("a05p - passo 1: o loop na mão (duas tools em sequência)");
        LoopNaMao.executar();

        passo("a05p - passo 2: chamadas paralelas");
        Paralelas.executar();

        passo("a05p - passo 3: quebrar de propósito (a05p.quebra escolhe o modo; em branco roda todos)");
        Quebrar.executar();

        passo("a05p - passo 4: aprovação humana antes de cancelar a nota");
        Aprovacao.executar();

        // ===== Lab a06p — MCP, Skills e tools: quando usar o quê =====
        // Passos 2 e 3 (plugar o servidor e a Skill no Claude Code) são feitos no terminal: veja o README.
        passo("a06p - passo 1: o servidor MCP e o protocolo (sem modelo, sem chave)");
        Cliente.executar();

        passo("a06p - passo 1: quebrar de propósito (o servidor escreve no stdout)");
        Cliente.quebrar();

        // ===== Lab a07p — Contexto é recurso escasso =====
        // Todos os passos usam o Sonnet 5 (a compactação não existe no Haiku 4.5). Custos aproximados abaixo.
        passo("a07p - passo 1: a curva do contexto (~US$ 0,24)");
        Crescer.executar();

        passo("a07p - passo 2: podar o que já foi lido (~US$ 0,10 por modo; a07p.modo escolhe)");
        Poda.executar();

        passo("a07p - passo 3: compactar (o caro: ~US$ 0,50)");
        Compactar.executar();

        passo("a07p - passo 4: isolar em subagentes (~US$ 0,32; a07p.pular-comparacao=true custa ~US$ 0,08)");
        Isolar.executar();

        // ===== Lab a08p — Workflow ou agente: a mesma fila das duas formas =====
        // Tudo roda no Haiku 4.5 (a08p.modelo troca). Custo de tudo: uns US$ 0,30; só o passo 4 é ~US$ 0,15.
        passo("a08p - passo 1: o workflow (~US$ 0,015)");
        Workflow.executar();

        passo("a08p - passo 2: o agente (~US$ 0,035)");
        Agente.executar();

        passo("a08p - passo 3a: secionar, responder e checar ao mesmo tempo (centavos)");
        Padroes.paralelo();

        passo("a08p - passo 3b: avaliador-otimizador (centavos)");
        Padroes.avaliador();

        passo("a08p - passo 4: os dois lado a lado, 3 rodadas de cada (~US$ 0,15)");
        Comparar.executar();

        // ===== Lab a09p — O mesmo agente, agora com o Agent SDK =====
        // Precisa do `claude` (Claude Code CLI) no PATH: o SDK o abre como subprocesso. Sonnet 5 por padrão
        // (a09p.modelo troca); cada passo custa alguns centavos.
        passo("a09p - passo 1: o agente sem loop (~US$ 0,03)");
        Sdk.executar();

        passo("a09p - passo 2: o agente é o objeto de opções (a09p.system, a09p.teto... mudam uma coisa por vez)");
        Opcoes.executar();

        passo("a09p - passo 3: o hook no lugar do if (a09p.limite=5000 deixa o cancelamento passar)");
        Hooks.executar();

        passo("a09p - passo 4: sessão retomada com resume");
        br.com.ntconsult.claude.labs.a09p.Sessao.executar();

        // ===== Lab a10p — A mesma tarefa pela API e pelo Claude Code =====
        // Passo 1 usa a chave da API; passos 2 a 4 abrem o `claude` (login desta máquina) dentro de
        // claude-code/a10p. Modelo: a10p.modelo (padrão Haiku 4.5). Tudo somado, uns US$ 0,15.
        passo("a10p - passo 1a: o pedido da API, inteiro (não envia nada)");
        Api.simular();

        passo("a10p - passo 1b: a pergunta sem contexto (centavos)");
        Api.executar(false);

        passo("a10p - passo 1b: a pergunta sem contexto (centavos)");
        Api.executar(false);

        passo("a10p - passo 1c: a mesma pergunta com o notas.json colado (centavos)");
        Api.executar(true);

        passo("a10p - passo 2: a mesma pergunta pelo Claude Code, com e sem o CLAUDE.md");
        Contexto.executar();

        passo("a10p - passo 3: skill e command com o mesmo nome");
        Homonimos.executar();

        passo("a10p - passo 4: sessão nova, auto memory e resume (escreve na auto memory do repositório!)");
        br.com.ntconsult.claude.labs.a10p.Sessao.executar();

        // ===== Lab a11p — Pinar o modelo, versionar o prompt e rodar a suíte antes e depois =====
        // Haiku 4.5 (o pinado em resources/labs/a11p/config/modelo.json) contra o candidato Sonnet 5.
        // O passo 1 é grátis; só o passo 3 custa de verdade (uns US$ 0,05).
        passo("a11p - passo 1: a mudança que não dá erro (contar tokens, grátis)");
        Contar.executar();

        passo("a11p - passo 2: as três quebras barulhentas (centavos)");
        Quebras.executar();

        passo("a11p - passo 3: a suíte antes e depois (~US$ 0,05; a11p.candidato troca o modelo)");
        Decisao.executar();

        passo("a11p - passo 4: o ciclo de vida, perguntado à API (grátis)");
        Ciclo.executar();

        // ===== Lab a12p — A injeção que chega, o hook que barra e a trace até a origem =====
        // Passos 1, 2 e 4 usam a API no Haiku 4.5 (a12p.modelo e a12p.modelo-triagem trocam): menos de US$ 0,01.
        // O passo 3 abre o `claude` dentro de claude-code/a12p e custa uns centavos.
        passo("a12p - passo 1: a mesma injeção, entregue por três caminhos (~US$ 0,004)");
        Injecao.executar();

        passo("a12p - passo 2: a triagem da saída da ferramenta (~US$ 0,002)");
        Classificador.executar();

        passo("a12p - passo 3: pedir × impedir, pelo Claude Code (4 chamadas do claude -p, centavos)");
        Protecao.executar();

        passo("a12p - passo 4: quebrar de propósito e ler a trace (centavos)");
        Trace.executar();
    }

    private static void passo(String titulo) {
        System.out.println("\n##### " + titulo + " #####");
    }
}
