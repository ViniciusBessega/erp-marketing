package erp_marketing.backend.iaexterna;

/**
 * A IA externa que gera imagem e legenda a partir do briefing e da foto do produto (RF52, RF53). O resto do
 * sistema só conhece esta interface: trocar de provedor é escrever outra implementação e mudar
 * app.ia-externa.provedor, sem tocar em mais nada (RNF12).
 * <p>
 * Implementações: {@link GeradorFalso} (padrão, sem internet) e {@link GeradorGemini}.
 */
public interface GeradorConteudoExterno {

	/** Nome gravado em chamada_api_externa.provedor (até 50 caracteres). */
	String provedor();

	/** Recusa a geração antes de chamar, se faltar configuração (ex.: chave vazia). Lança NegocioException. */
	void verificarConfiguracao();

	/**
	 * Uma chamada à IA. Sem imagem de referência no pedido, gera só a legenda (RN11).
	 *
	 * @throws FalhaIaExternaException se a IA não entregou o conteúdo
	 */
	ConteudoGerado gerar(PedidoConteudo pedido);

}
