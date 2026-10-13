package erp_marketing.backend.importacao.dto;

import java.time.LocalDateTime;

import erp_marketing.backend.importacao.entity.Importacao;
import erp_marketing.backend.importacao.entity.StatusImportacao;
import erp_marketing.backend.importacao.entity.TipoImportacao;

/** Linha do histórico de importações. desfeitaEm preenchida = confirmada e depois desfeita. */
public record ImportacaoResumo(Long id, TipoImportacao tipo, String arquivoNome, StatusImportacao status,
		int totalLinhas, int linhasComErro, LocalDateTime criadaEm, String usuarioNome, LocalDateTime desfeitaEm) {

	public static ImportacaoResumo de(Importacao i) {
		return new ImportacaoResumo(i.getId(), i.getTipo(), i.getArquivoNome(), i.getStatus(), i.getTotalLinhas(),
				i.getLinhasComErro(), i.getCriadaEm(), i.getUsuario().getNome(), i.getDesfeitaEm());
	}

}
