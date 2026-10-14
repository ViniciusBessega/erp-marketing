package erp_marketing.backend.slm.dto;

import java.time.LocalDateTime;

/**
 * Progresso da carga inicial (RF46, RNF07: pode demorar, mas mostra o progresso).
 *
 * @param situacao   NAO_INICIADA, EM_ANDAMENTO, CONCLUIDA ou ERRO
 * @param percentual de 0 a 100
 * @param etapa      o que está sendo feito agora, em português
 */
public record ProgressoCarga(String situacao, int percentual, String etapa, String erro, LocalDateTime inicio,
		LocalDateTime fim) {

	public static final String NAO_INICIADA = "NAO_INICIADA";
	public static final String EM_ANDAMENTO = "EM_ANDAMENTO";
	public static final String CONCLUIDA = "CONCLUIDA";
	public static final String ERRO = "ERRO";

	public static ProgressoCarga naoIniciada() {
		return new ProgressoCarga(NAO_INICIADA, 0, null, null, null, null);
	}

	public boolean emAndamento() {
		return EM_ANDAMENTO.equals(situacao);
	}

}
