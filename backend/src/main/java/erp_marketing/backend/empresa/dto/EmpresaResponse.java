package erp_marketing.backend.empresa.dto;

import java.util.List;

import erp_marketing.backend.empresa.entity.Empresa;
import erp_marketing.backend.empresa.entity.TomVoz;

/** Tudo da empresa, menos os bytes dos logos (que têm endpoints próprios). */
public record EmpresaResponse(String nome, String segmento, String descricao, String publicoAlvo, String slogan,
		TomVoz tomVoz, String tomVozDescricao, boolean possuiLogo, boolean possuiLogoAlternativo,
		List<RedeSocialResponse> redesSociais,
		List<CorDto> cores, List<TermoProibidoResponse> termosProibidos) {

	public static EmpresaResponse de(Empresa e) {
		return new EmpresaResponse(e.getNome(), e.getSegmento(), e.getDescricao(), e.getPublicoAlvo(),
				e.getSlogan(), e.getTomVoz(), e.getTomVozDescricao(), e.possuiLogo(), e.possuiLogoAlternativo(),
				e.getRedesSociais().stream().map(RedeSocialResponse::de).toList(),
				e.getCores().stream().map(CorDto::de).toList(),
				e.getTermosProibidos().stream().map(TermoProibidoResponse::de).toList());
	}

}
