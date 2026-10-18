package erp_marketing.backend.iaexterna;

/**
 * O que vai para a IA externa (RF52, RN13): o texto do prompt (briefing, cores e dados da empresa e do produto),
 * a proporção da imagem (RN30) e a foto principal do produto já redimensionada (RNF08). Nada de cliente.
 *
 * @param proporcao       "1:1" (feed) ou "9:16" (stories)
 * @param imagemReferencia foto do produto; nula se o produto não tem imagem principal (RN11: só legenda)
 */
public record PedidoConteudo(String prompt, String proporcao, byte[] imagemReferencia, String mimeReferencia) {

	public boolean comImagem() {
		return imagemReferencia != null;
	}

}
