package erp_marketing.backend.empresa.dto;

import erp_marketing.backend.empresa.entity.TermoProibido;

public record TermoProibidoResponse(Long id, String termo) {

	public static TermoProibidoResponse de(TermoProibido t) {
		return new TermoProibidoResponse(t.getId(), t.getTermo());
	}

}
