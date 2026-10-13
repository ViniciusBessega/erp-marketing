package erp_marketing.backend.cliente.dto;

import java.time.LocalDateTime;

import erp_marketing.backend.cliente.entity.ConsentimentoLgpd;

/** Uma linha do histórico de consentimento LGPD (RF28, RF29). */
public record ConsentimentoResponse(Long id, LocalDateTime dataAceite, LocalDateTime dataRevogacao,
		String registradoPorNome, boolean ativo) {

	public static ConsentimentoResponse de(ConsentimentoLgpd c) {
		return new ConsentimentoResponse(c.getId(), c.getDataAceite(), c.getDataRevogacao(),
				c.getRegistradoPor().getNome(), c.isAtivo());
	}

}
