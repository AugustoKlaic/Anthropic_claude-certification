package br.com.ntconsult.claude.labs.a09p;

import br.com.ntconsult.claude.commons.Config;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Os dados e a regra do Faturei: as mesmas notas, os mesmos clientes e as mesmas três tools da aula 5.
 * O que muda é a embalagem: lá o nosso loop chamava {@code executar()}; aqui quem chama é o servidor MCP
 * ({@link Servidor}), que o Claude Code inicia como subprocesso.
 *
 * <p>Esta classe roda em DOIS processos: no servidor (que executa as tools) e no programa principal (o hook
 * do passo 3 consulta o valor da nota). Por isso ela não escreve nada no stdout.
 */
public final class Faturei {

    public static final String MODELO = Config.get("a09p.modelo", "claude-sonnet-5");

    // A chave do mcpServers vira o prefixo do nome: mcp__faturei__buscar_nota.
    public static final String SERVIDOR = "faturei";
    public static final String BUSCAR_NOTA = "mcp__faturei__buscar_nota";
    public static final String BUSCAR_CLIENTE = "mcp__faturei__buscar_cliente";
    public static final String CANCELAR_NOTA = "mcp__faturei__cancelar_nota";
    public static final List<String> TOOLS = List.of(BUSCAR_NOTA, BUSCAR_CLIENTE, CANCELAR_NOTA);

    /** Valor (em reais) acima do qual cancelar exige gente: é o número que o hook do passo 3 usa. */
    public static final int LIMITE_CANCELAMENTO = Integer.parseInt(Config.get("a09p.limite", "1000"));

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private record Nota(String numero, @JsonProperty("cliente_id") String clienteId, double valor,
            @JsonProperty("emitida_em") String emitidaEm, String status, String motivo) {}

    private record Cliente(@JsonProperty("cliente_id") String clienteId, String nome, String plano, String situacao) {}

    private static final List<Nota> NOTAS = new ArrayList<>(List.of(
            new Nota("1043", "C-31007", 1250, "2026-10-19", "rejeitada", "CFOP 5102 incompatível com destinatário de outro estado"),
            new Nota("1044", "C-31007", 1250, "2026-10-20", "emitida", null),
            new Nota("1045", "C-31007", 1250, "2026-10-20", "emitida", null),
            new Nota("1051", "C-20417", 89.9, "2026-10-21", "emitida", null)));

    private static final List<Cliente> CLIENTES = List.of(
            new Cliente("C-31007", "Padaria Estrela Ltda", "Pro", "ativa"),
            new Cliente("C-20417", "Ana Souza MEI", "Essencial", "suspensa por falta de pagamento"));

    private static final ObjectMapper JSON = new ObjectMapper();

    private Faturei() {}

    /** O valor da nota, ou null se ela não existe. É o que o hook consulta antes de deixar cancelar. */
    public static Double valorDaNota(String numero) {
        return NOTAS.stream().filter(n -> n.numero().equals(numero)).map(Nota::valor).findFirst().orElse(null);
    }

    // As três funções abaixo lançam IllegalStateException com a frase que o Claude vai ler: o servidor
    // devolve como resultado com isError, e o modelo se corrige. É o erro() do TypeScript.

    public static String buscarNota(String numero) {
        Nota nota = achar(numero);
        if (nota == null) {
            throw new IllegalStateException("Nota " + numero + " não encontrada. Os números do Faturei têm 4 dígitos e "
                    + "começam em 1000. Peça ao usuário para conferir o número no PDF da nota.");
        }
        return json(nota);
    }

    public static String buscarCliente(String clienteId) {
        Cliente cliente = CLIENTES.stream().filter(c -> c.clienteId().equals(clienteId)).findFirst().orElse(null);
        if (cliente == null) {
            throw new IllegalStateException("Cliente " + clienteId + " não encontrado. O código tem o formato C-NNNNN "
                    + "e vem no campo cliente_id de buscar_nota.");
        }
        return json(cliente);
    }

    public static String cancelarNota(String numero, String motivo) {
        Nota nota = achar(numero);
        if (nota == null) {
            throw new IllegalStateException("Nota " + numero + " não encontrada. Nada foi cancelado.");
        }
        if (!nota.status().equals("emitida")) {
            throw new IllegalStateException("A nota " + numero + " está " + nota.status()
                    + ": só nota emitida pode ser cancelada. Nada foi cancelado.");
        }
        NOTAS.set(NOTAS.indexOf(nota), new Nota(nota.numero(), nota.clienteId(), nota.valor(), nota.emitidaEm(), "cancelada", null));
        Map<String, String> resultado = new LinkedHashMap<>();
        resultado.put("numero", nota.numero());
        resultado.put("status", "cancelada");
        resultado.put("motivo", motivo);
        return json(resultado);
    }

    private static Nota achar(String numero) {
        return NOTAS.stream().filter(n -> n.numero().equals(numero)).findFirst().orElse(null);
    }

    private static String json(Object valor) {
        try {
            return JSON.writeValueAsString(valor);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
