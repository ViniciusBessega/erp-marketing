package erp_marketing.backend.slm.cliente;

import java.math.BigDecimal;

/**
 * Resposta do modelo, com as métricas que o Ollama devolve junto.
 *
 * @param conteudo          o texto gerado (deveria ser um JSON no formato pedido, mas precisa ser validado)
 * @param duracaoMs         tempo medido pelo ERP, do envio até a resposta chegar
 * @param cargaMs           tempo que o Ollama gastou carregando o modelo na memória (zero se já estava carregado)
 * @param tokensEntrada     prompt_eval_count: tokens da entrada que o modelo leu
 * @param tokensSaida       eval_count: tokens gerados
 * @param tokensPorSegundo  velocidade de geração (tokens gerados / tempo de geração)
 */
public record RespostaModelo(String conteudo, long duracaoMs, Long cargaMs, Integer tokensEntrada,
		Integer tokensSaida, BigDecimal tokensPorSegundo) {
}
