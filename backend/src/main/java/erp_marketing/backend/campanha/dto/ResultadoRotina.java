package erp_marketing.backend.campanha.dto;

import java.time.LocalDate;

/**
 * O que a rotina das datas comemorativas (RF44) fez para uma data numa loja.
 *
 * @param situacao CRIADA, JA_EXISTIA, IGNORADA (regra de negócio, ex.: loja sem produto com saldo) ou ERRO (SLM)
 */
public record ResultadoRotina(String dataComemorativa, LocalDate data, Long lojaId, String lojaNome,
		String situacao, Long campanhaId, String mensagem) {
}
