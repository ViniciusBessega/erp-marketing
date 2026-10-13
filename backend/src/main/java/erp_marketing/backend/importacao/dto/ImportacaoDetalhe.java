package erp_marketing.backend.importacao.dto;

import java.time.LocalDateTime;
import java.util.List;

import erp_marketing.backend.importacao.entity.Importacao;
import erp_marketing.backend.importacao.entity.StatusImportacao;
import erp_marketing.backend.importacao.entity.TipoImportacao;

/**
 * Importação com o relatório de erros por linha (RF36).
 * podeDesfazer = confirmada e com a origem dos registros guardada (V5). desfeitaEm = quando foi desfeita.
 */
public record ImportacaoDetalhe(Long id, TipoImportacao tipo, String arquivoNome, StatusImportacao status,
		int totalLinhas, int linhasComErro, LocalDateTime criadaEm, String usuarioNome, boolean podeDesfazer,
		LocalDateTime desfeitaEm, List<ErroLinhaResponse> erros) {

	public static ImportacaoDetalhe de(Importacao i) {
		return new ImportacaoDetalhe(i.getId(), i.getTipo(), i.getArquivoNome(), i.getStatus(), i.getTotalLinhas(),
				i.getLinhasComErro(), i.getCriadaEm(), i.getUsuario().getNome(),
				i.getStatus() == StatusImportacao.CONFIRMADA && i.isOrigemRegistrada(), i.getDesfeitaEm(),
				i.getErros().stream().map(ErroLinhaResponse::de).toList());
	}

}
