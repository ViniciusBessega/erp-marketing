package erp_marketing.backend.empresa.dto;

import erp_marketing.backend.empresa.entity.EmpresaRedeSocial;
import erp_marketing.backend.empresa.entity.RedeSocialEmpresa;

/** Rede social da empresa com o link já montado (o link não é gravado, é calculado). */
public record RedeSocialResponse(RedeSocialEmpresa rede, String endereco, String link) {

	public static RedeSocialResponse de(EmpresaRedeSocial r) {
		return new RedeSocialResponse(r.getRede(), r.getEndereco(), r.getRede().link(r.getEndereco()));
	}

}
