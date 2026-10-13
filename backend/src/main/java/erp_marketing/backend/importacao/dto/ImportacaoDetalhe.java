package erp_marketing.backend.importacao.dto;

import java.time.LocalDateTime;
import java.util.List;

import erp_marketing.backend.importacao.entity.Importacao;
import erp_marketing.backend.importacao.entity.StatusImportacao;
import erp_marketing.backend.importacao.entity.TipoImportacao;

/** Importação com o relatório de erros por linha (RF36). */
public record ImportacaoDetalhe(Long id, TipoImportacao tipo, String arquivoNome, StatusImportacao status,
		int totalLinhas, int linhasComErro, LocalDateTime criadaEm, String usuarioNome,
		List<ErroLinhaResponse> erros) {

	public static ImportacaoDetalhe de(Importacao i) {
		return new ImportacaoDetalhe(i.getId(), i.getTipo(), i.getArquivoNome(), i.getStatus(), i.getTotalLinhas(),
				i.getLinhasComErro(), i.getCriadaEm(), i.getUsuario().getNome(),
				i.getErros().stream().map(ErroLinhaResponse::de).toList());
	}

}
