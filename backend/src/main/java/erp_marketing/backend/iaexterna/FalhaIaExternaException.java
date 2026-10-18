package erp_marketing.backend.iaexterna;

import org.springframework.http.HttpStatus;

/**
 * A IA externa não entregou o conteúdo. A mensagem é em português e diz o que fazer; "transitoria" diz se vale
 * tentar de novo (RNF10): tempo esgotado e servidor fora do ar sim; chave inválida e cota esgotada não, porque a
 * resposta seria a mesma.
 * <p>
 * As falhas são criadas pelos métodos de fábrica abaixo, usados tanto pelo {@link GeradorGemini} quanto pelo
 * {@link GeradorFalso}: assim a simulação mostra exatamente as mesmas mensagens da API real.
 */
public class FalhaIaExternaException extends RuntimeException {

	private static final String BRIEFING_SALVO = " O briefing da campanha continua salvo.";

	private final HttpStatus status;
	private final boolean transitoria;

	public FalhaIaExternaException(HttpStatus status, boolean transitoria, String mensagem) {
		super(mensagem);
		this.status = status;
		this.transitoria = transitoria;
	}

	public HttpStatus getStatus() {
		return status;
	}

	public boolean isTransitoria() {
		return transitoria;
	}

	// ------------------------------------------------------------------ passageiras (ganham novas tentativas)

	public static FalhaIaExternaException tempoEsgotado(int segundos) {
		return new FalhaIaExternaException(HttpStatus.GATEWAY_TIMEOUT, true, "A IA externa não respondeu em "
				+ segundos + " segundos." + BRIEFING_SALVO + " Tente de novo em alguns minutos.");
	}

	public static FalhaIaExternaException indisponivel(int statusHttp) {
		return new FalhaIaExternaException(HttpStatus.BAD_GATEWAY, true, "O serviço da IA externa está "
				+ "instável ou sobrecarregado (HTTP " + statusHttp + ")." + BRIEFING_SALVO
				+ " Tente de novo em alguns minutos.");
	}

	public static FalhaIaExternaException semConexao() {
		return new FalhaIaExternaException(HttpStatus.SERVICE_UNAVAILABLE, true, "Não foi possível conectar à IA "
				+ "externa. Verifique a conexão do servidor com a internet." + BRIEFING_SALVO);
	}

	public static FalhaIaExternaException semImagem(String motivo) {
		return new FalhaIaExternaException(HttpStatus.BAD_GATEWAY, true, "A IA externa respondeu, mas não devolveu "
				+ "a imagem" + (motivo == null || motivo.isBlank() ? "" : " (motivo informado: " + motivo + ")")
				+ "." + BRIEFING_SALVO + " Gere de novo; se repetir, ajuste a descrição da imagem no briefing.");
	}

	public static FalhaIaExternaException imagemIlegivel() {
		return new FalhaIaExternaException(HttpStatus.BAD_GATEWAY, true,
				"A IA externa devolveu uma imagem que não pôde ser lida." + BRIEFING_SALVO);
	}

	public static FalhaIaExternaException semLegenda() {
		return new FalhaIaExternaException(HttpStatus.BAD_GATEWAY, true,
				"A IA externa respondeu sem a legenda." + BRIEFING_SALVO + " Gere de novo.");
	}

	// ------------------------------------------------------------------ definitivas (sem nova tentativa)

	public static FalhaIaExternaException chaveInvalida() {
		return new FalhaIaExternaException(HttpStatus.BAD_GATEWAY, false, "A chave da IA externa foi recusada "
				+ "(inválida, revogada ou sem permissão para este modelo). Gere uma chave nova no Google AI Studio "
				+ "(aistudio.google.com/apikey), coloque em IA_EXTERNA_API_KEY no arquivo .env e reinicie o sistema."
				+ BRIEFING_SALVO);
	}

	/** @param semCotaNoPlano o Google informou limite zero: o plano gratuito não inclui o modelo de imagem */
	public static FalhaIaExternaException cotaEsgotada(boolean semCotaNoPlano) {
		String motivo = semCotaNoPlano
				? "O plano da sua chave não tem cota para o modelo de imagem (no plano gratuito do Gemini os "
						+ "modelos de imagem podem ter cota zero). Ative o faturamento do projeto no Google AI Studio "
						+ "ou use outro modelo em IA_EXTERNA_MODELO."
				: "O limite de uso da IA externa foi atingido. Espere alguns minutos (ou até o dia seguinte, se for "
						+ "o limite diário) e gere de novo, ou aumente a cota no Google AI Studio.";
		return new FalhaIaExternaException(HttpStatus.TOO_MANY_REQUESTS, false,
				"Cota da IA externa esgotada (HTTP 429). " + motivo + BRIEFING_SALVO);
	}

	public static FalhaIaExternaException modeloInexistente(String modelo) {
		return new FalhaIaExternaException(HttpStatus.BAD_GATEWAY, false, "O modelo \"" + modelo + "\" não existe "
				+ "ou não está disponível para a sua chave. Confira IA_EXTERNA_MODELO no arquivo .env." + BRIEFING_SALVO);
	}

	public static FalhaIaExternaException recusado(String detalhe) {
		return new FalhaIaExternaException(HttpStatus.BAD_GATEWAY, false, "A IA externa recusou o pedido"
				+ (detalhe == null || detalhe.isBlank() ? "" : ": " + detalhe) + "." + BRIEFING_SALVO
				+ " Se o motivo for o conteúdo, ajuste os textos do briefing e gere de novo.");
	}

}
