package erp_marketing.backend.slm.cliente;

import java.util.List;

/**
 * O modelo de linguagem interno (SLM). A implementação real é o ClienteOllama; nos testes entra um modelo falso,
 * porque o Ollama não roda no ambiente de testes.
 */
public interface ModeloLinguagem {

	/** Envia o pedido e devolve a resposta. Lança FalhaSlmException se o modelo não responder. */
	RespostaModelo conversar(PedidoModelo pedido);

	/** Nomes dos modelos instalados (ex.: qwen3:4b). Lança FalhaSlmException se o Ollama estiver fora do ar. */
	List<String> modelosInstalados();

}
