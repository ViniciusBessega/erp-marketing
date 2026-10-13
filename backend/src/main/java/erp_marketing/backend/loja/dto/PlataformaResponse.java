package erp_marketing.backend.loja.dto;

import erp_marketing.backend.loja.entity.PlataformaOnline;

public record PlataformaResponse(Long id, String nome, String link, boolean ativo) {

	public static PlataformaResponse de(PlataformaOnline p) {
		return new PlataformaResponse(p.getId(), p.getNome(), p.getLink(), p.isAtivo());
	}

}
