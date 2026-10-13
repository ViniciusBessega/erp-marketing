package erp_marketing.backend.loja.dto;

import java.util.List;

import erp_marketing.backend.loja.entity.Loja;
import erp_marketing.backend.loja.entity.TipoLoja;

/** Loja completa, com todas as plataformas (ativas e inativas). */
public record LojaResponse(Long id, String nome, TipoLoja tipo, String cep, String logradouro, String numero,
		String complemento, String bairro, String cidade, String uf, String horarioFuncionamento, boolean ativo,
		List<PlataformaResponse> plataformas) {

	public static LojaResponse de(Loja l) {
		return new LojaResponse(l.getId(), l.getNome(), l.getTipo(), l.getCep(), l.getLogradouro(), l.getNumero(),
				l.getComplemento(), l.getBairro(), l.getCidade(), l.getUf(), l.getHorarioFuncionamento(), l.isAtivo(),
				l.getPlataformas().stream().map(PlataformaResponse::de).toList());
	}

}
