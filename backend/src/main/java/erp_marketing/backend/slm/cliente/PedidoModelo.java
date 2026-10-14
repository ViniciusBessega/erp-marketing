package erp_marketing.backend.slm.cliente;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Um pedido ao modelo de linguagem: instruções (mensagem de sistema), a mensagem do usuário com os dados,
 * o JSON Schema que a resposta deve seguir e os parâmetros de geração.
 *
 * @param seed nulo nos envios normais; a comparação de modelos fixa uma seed por repetição
 */
public record PedidoModelo(String modelo, String instrucoes, String mensagem, Map<String, Object> esquema,
		BigDecimal temperatura, int numCtx, Integer seed, String keepAlive, Duration timeout) {

	/**
	 * Corpo do POST /api/chat do Ollama. É exatamente isto que vai pela rede e é isto que fica gravado em
	 * contexto_slm.conteudo (rastreabilidade do experimento).
	 * <ul>
	 * <li>stream: false — a resposta vem inteira, num JSON só;</li>
	 * <li>think: false — desliga o modo de raciocínio (Qwen3), que estoura o tempo em CPU;</li>
	 * <li>format — o JSON Schema: o Ollama restringe a geração para seguir esse formato (saída estruturada).</li>
	 * </ul>
	 */
	public Map<String, Object> corpoOllama() {
		Map<String, Object> opcoes = new LinkedHashMap<>();
		opcoes.put("temperature", temperatura);
		opcoes.put("num_ctx", numCtx);
		if (seed != null) {
			opcoes.put("seed", seed);
		}
		Map<String, Object> corpo = new LinkedHashMap<>();
		corpo.put("model", modelo);
		corpo.put("messages", List.of(
				Map.of("role", "system", "content", instrucoes),
				Map.of("role", "user", "content", mensagem)));
		corpo.put("format", esquema);
		corpo.put("stream", false);
		corpo.put("think", false);
		corpo.put("keep_alive", keepAlive);
		corpo.put("options", opcoes);
		return corpo;
	}

}
