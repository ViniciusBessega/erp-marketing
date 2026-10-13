package erp_marketing.backend.importacao.dto;

import erp_marketing.backend.importacao.entity.ImportacaoErro;

/** Erro de uma linha do arquivo (RF36). Campo nulo = erro da linha inteira. */
public record ErroLinhaResponse(int linha, String campo, String mensagem) {

	public static ErroLinhaResponse de(ImportacaoErro e) {
		return new ErroLinhaResponse(e.getLinha(), e.getCampo(), e.getMensagem());
	}

}
