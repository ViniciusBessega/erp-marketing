package erp_marketing.backend.slm.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Proposta de promoção que acompanha o briefing quando o Administrador pede. Fica gravada dentro de
 * campanha.briefing (JSONB), junto com o resto do briefing.
 * <p>
 * Os seis primeiros campos vêm da SLM: ela decide SE e POR QUE fazer promoção, o percentual e quando (em dias a
 * partir de hoje). Os campos "sugerido" são calculados pelo ERP a partir deles (o preço e as datas de verdade),
 * porque modelos pequenos erram contas. "aplicada" é o que o Administrador gravou no produto, depois de revisar.
 *
 * @param recomendada        a SLM acha que a promoção ajuda a vender este produto agora
 * @param motivo             por que fazer (ou não fazer) a promoção, com números dos dados
 * @param comoFazer          como fazer: mecânica, duração e como divulgar
 * @param percentualDesconto desconto proposto, de 5 a 50%
 * @param inicioEmDias       em quantos dias, a partir de hoje, a promoção começa (0 = hoje)
 * @param duracaoDias        quantos dias a promoção dura
 * @param precoSugerido      preço com o desconto, calculado pelo ERP
 * @param inicioSugerido     primeiro dia, calculado pelo ERP
 * @param fimSugerido        último dia, calculado pelo ERP
 * @param aplicada           a promoção gravada no produto pelo Administrador; nula enquanto não aplicar
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PropostaPromocao(Boolean recomendada, String motivo, String comoFazer, Integer percentualDesconto,
		Integer inicioEmDias, Integer duracaoDias, BigDecimal precoSugerido, LocalDate inicioSugerido,
		LocalDate fimSugerido, Aplicada aplicada) {

	public static final int PERCENTUAL_MINIMO = 5;
	public static final int PERCENTUAL_MAXIMO = 50;
	public static final int MAXIMO_DIAS = 60;

	/** O que foi gravado no produto (preço e período), e quando. */
	public record Aplicada(BigDecimal precoPromocional, LocalDate inicio, LocalDate fim, LocalDateTime aplicadaEm) {
	}

	/**
	 * O ERP transforma o percentual e os dias da SLM em preço e datas. Ex.: preço R$ 89,90, 15%, começa em 3
	 * dias e dura 7 → R$ 76,42, de hoje+3 a hoje+9.
	 */
	public PropostaPromocao calculada(BigDecimal preco, LocalDate hoje) {
		BigDecimal fator = BigDecimal.valueOf(100L - percentualDesconto).divide(BigDecimal.valueOf(100));
		LocalDate inicio = hoje.plusDays(inicioEmDias);
		return new PropostaPromocao(recomendada, motivo, comoFazer, percentualDesconto, inicioEmDias, duracaoDias,
				preco.multiply(fator).setScale(2, RoundingMode.HALF_UP), inicio, inicio.plusDays(duracaoDias - 1L),
				aplicada);
	}

	public PropostaPromocao comAplicada(Aplicada nova) {
		return new PropostaPromocao(recomendada, motivo, comoFazer, percentualDesconto, inicioEmDias, duracaoDias,
				precoSugerido, inicioSugerido, fimSugerido, nova);
	}

}
