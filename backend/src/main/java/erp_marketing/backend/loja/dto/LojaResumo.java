package erp_marketing.backend.loja.dto;

import erp_marketing.backend.loja.entity.Loja;
import erp_marketing.backend.loja.entity.TipoLoja;

/** Dados mínimos da loja, para seletores e para o vínculo com usuários. */
public record LojaResumo(Long id, String nome, TipoLoja tipo, boolean ativo) {

	public static LojaResumo de(Loja l) {
		return new LojaResumo(l.getId(), l.getNome(), l.getTipo(), l.isAtivo());
	}

}
