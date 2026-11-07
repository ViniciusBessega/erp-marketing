package erp_marketing.backend.iaexterna;

/**
 * O que vai para a IA externa (RF52, RN13): o texto do prompt (briefing, cores e dados da empresa e do produto),
 * a proporção da imagem (RN30), a foto principal do produto e o logo da empresa, já redimensionados (RNF08).
 * Nada de cliente.
 * <p>
 * Cada imagem vai marcada com um rótulo (as constantes abaixo), para o prompt dizer qual é qual.
 *
 * @param proporcao        "4:5" (feed) ou "9:16" (stories)
 * @param imagemReferencia foto do produto; nula se o produto não tem imagem principal (RN11: só legenda)
 * @param logo             logo da empresa em PNG, para a IA compor na arte sem alterar (RN20); nulo se a empresa não
 *                         tem logo ou se não há imagem a gerar
 * @param logoAlternativo  o mesmo logo em outra cor (ex.: branco para fundo escuro), em PNG; nulo se não cadastrado
 */
public record PedidoConteudo(String prompt, String proporcao, byte[] imagemReferencia, String mimeReferencia,
		byte[] logo, byte[] logoAlternativo) {

	public static final String ROTULO_PRODUTO = "FOTO DO PRODUTO";
	public static final String ROTULO_LOGO = "LOGO DA EMPRESA";
	public static final String ROTULO_LOGO_ALTERNATIVO = "LOGO DA EMPRESA, VERSÃO ALTERNATIVA";

	/** Sem logo. */
	public PedidoConteudo(String prompt, String proporcao, byte[] imagemReferencia, String mimeReferencia) {
		this(prompt, proporcao, imagemReferencia, mimeReferencia, null, null);
	}

	public boolean comImagem() {
		return imagemReferencia != null;
	}

}
