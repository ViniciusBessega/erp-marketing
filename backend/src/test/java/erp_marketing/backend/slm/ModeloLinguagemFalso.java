package erp_marketing.backend.slm;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.http.HttpStatus;

import erp_marketing.backend.slm.cliente.FalhaSlmException;
import erp_marketing.backend.slm.cliente.ModeloLinguagem;
import erp_marketing.backend.slm.cliente.PedidoModelo;
import erp_marketing.backend.slm.cliente.RespostaModelo;
import erp_marketing.backend.slm.service.PromptsSlm;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Modelo falso para os testes (o Ollama não roda no ambiente de testes). Por padrão responde um JSON válido,
 * escolhendo o primeiro produto candidato enviado; os testes podem enfileirar respostas específicas (ex.: JSON
 * inválido) e conferir os pedidos recebidos.
 */
public class ModeloLinguagemFalso implements ModeloLinguagem {

	public static final List<String> INSTALADOS = List.of("qwen3:4b", "gemma3:4b", "llama3.2:3b");

	private final JsonMapper json = JsonMapper.builder().build();
	private final Deque<String> respostasEnfileiradas = new ArrayDeque<>();
	private final List<PedidoModelo> pedidos = new CopyOnWriteArrayList<>();
	private volatile int tokensEntrada = 1000;

	/** Volta ao comportamento padrão (chamar no @BeforeEach). */
	public synchronized void reiniciar() {
		respostasEnfileiradas.clear();
		pedidos.clear();
		tokensEntrada = 1000;
	}

	/** As próximas chamadas devolvem estes textos, na ordem; depois, volta à resposta padrão. */
	public synchronized void enfileirar(String... respostas) {
		respostasEnfileiradas.addAll(List.of(respostas));
	}

	public void tokensEntrada(int tokens) {
		this.tokensEntrada = tokens;
	}

	public List<PedidoModelo> pedidos() {
		return pedidos;
	}

	@Override
	public List<String> modelosInstalados() {
		return INSTALADOS;
	}

	@Override
	public RespostaModelo conversar(PedidoModelo pedido) {
		pedidos.add(pedido);
		if (!INSTALADOS.contains(pedido.modelo())) {
			throw new FalhaSlmException(HttpStatus.UNPROCESSABLE_CONTENT,
					"O modelo \"" + pedido.modelo() + "\" não está instalado no Ollama.");
		}
		String enfileirada;
		synchronized (this) {
			enfileirada = respostasEnfileiradas.poll();
		}
		String texto = enfileirada != null ? enfileirada : respostaPadrao(pedido);
		return new RespostaModelo(texto, 5, 2L, tokensEntrada, 200, new BigDecimal("12.50"));
	}

	/** Uma resposta válida para o esquema pedido. */
	private String respostaPadrao(PedidoModelo pedido) {
		Map<String, Object> propriedades = propriedades(pedido.esquema());
		if (propriedades.containsKey("resumo")) {
			return json.writeValueAsString(Map.of("resumo", "Empresa de teste.", "pontosFortes", List.of("Vendas"),
					"sazonalidade", "Sem dados.", "oportunidades", List.of(), "alertas", List.of()));
		}
		JsonNode dados = dados(pedido.mensagem());
		long produto = dados.path("produtosCandidatos").path(0).path("id").asLong();
		if (propriedades.containsKey("sugestoes")) {
			Map<String, Object> sugestao = new java.util.LinkedHashMap<>(Map.of("produtoId", produto,
					"publico", "Adultos", "objetivo", "Girar o estoque", "justificativa", "Produto parado."));
			// Com a análise de promoção pedida, o esquema da sugestão tem os campos de promoção
			Map<String, Object> esquemaSugestao = (Map<String, Object>) ((Map<String, Object>) propriedades
					.get("sugestoes")).get("items");
			if (propriedades(esquemaSugestao).containsKey("promocaoRecomendada")) {
				sugestao.put("promocaoRecomendada", true);
				sugestao.put("motivoPromocao", "Parado há 90 dias com 10 unidades em estoque.");
			}
			return json.writeValueAsString(Map.of("sugestoes", List.of(sugestao)));
		}
		JsonNode pedidoUsuario = dados.path("pedido");
		Map<String, Object> briefing = new java.util.LinkedHashMap<>();
		briefing.put("produtoId", produto);
		briefing.put("publico", "Adultos da cidade");
		briefing.put("objetivo", "Aumentar as vendas");
		briefing.put("tomVoz", "Descontraído");
		// A mensagem cita o produto pelo nome, como o validador exige
		briefing.put("mensagemPrincipal", "Conheça " + dados.path("produtosCandidatos").path(0).path("nome").asString());
		briefing.put("chamadaParaAcao", "Visite a loja");
		briefing.put("redeSocial", pedidoUsuario.path("redeSocial").asString());
		briefing.put("formato", pedidoUsuario.path("formato").asString());
		briefing.put("promptImagem", "Produto sobre mesa de madeira, luz natural");
		briefing.put("justificativa", "Os dados mostram potencial.");
		briefing.put("tituloImagem", "Novidade que faz diferença");
		// Imita um modelo pequeno real: sem aviso a dar, escreveu "string vazia" em vez de "" (o sistema limpa)
		briefing.put("avisoDados", pedido.mensagem().contains("não há aviso para dar") ? "string vazia" : "");
		if (propriedades.containsKey("promocao")) {
			// 20% de desconto, começando em 2 dias e durando 7
			briefing.put("promocao", Map.of("recomendada", true, "motivo", "Parado há 90 dias com estoque alto.",
					"comoFazer", "Desconto por uma semana, divulgado no feed.", "percentualDesconto", 20,
					"inicioEmDias", 2, "duracaoDias", 7));
		}
		return json.writeValueAsString(briefing);
	}

	@SuppressWarnings("unchecked")
	private static Map<String, Object> propriedades(Map<String, Object> esquema) {
		return (Map<String, Object>) esquema.get("properties");
	}

	/**
	 * O JSON de dados: a linha logo depois do marcador (o JSON é compacto, numa linha só). Não dá para cortar na
	 * última "}" da mensagem, porque o texto da tarefa também pode ter chaves (ex.: "{plataforma}").
	 */
	private JsonNode dados(String mensagem) {
		String depois = mensagem.substring(mensagem.indexOf(PromptsSlm.MARCADOR_DADOS)
				+ PromptsSlm.MARCADOR_DADOS.length()).stripLeading();
		int fimLinha = depois.indexOf('\n');
		return json.readTree(fimLinha >= 0 ? depois.substring(0, fimLinha) : depois);
	}

}
