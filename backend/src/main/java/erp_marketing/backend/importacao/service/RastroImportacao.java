package erp_marketing.backend.importacao.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import erp_marketing.backend.importacao.entity.Importacao;

/**
 * Registra de qual importação veio cada registro criado na confirmação (coluna importacao_id, V5), para que a
 * importação possa ser desfeita depois ({@link DesfazerImportacao}).
 * A coluna não é mapeada nas entidades: os registros são criados pelos serviços de sempre (ClienteService,
 * ProdutoService...) e marcados logo depois, na mesma transação, por um UPDATE direto.
 */
@Component
public class RastroImportacao {

	/** Tabelas que guardam a origem. O nome vem daqui, nunca de fora, por isso pode ir no SQL. */
	public enum Tabela {
		CLIENTE("cliente"),
		CATEGORIA("categoria"),
		PRODUTO("produto"),
		VENDA("venda"),
		MOVIMENTACAO_ESTOQUE("movimentacao_estoque");

		private final String nome;

		Tabela(String nome) {
			this.nome = nome;
		}
	}

	private final JdbcTemplate jdbc;

	public RastroImportacao(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/**
	 * Marca o registro como criado pela importação. O INSERT já aconteceu (ids IDENTITY são gravados na hora
	 * do save), e o UPDATE roda na mesma conexão e transação da confirmação.
	 */
	public void marcar(Tabela tabela, Long id, Importacao importacao) {
		jdbc.update("update " + tabela.nome + " set importacao_id = ? where id = ?", importacao.getId(), id);
	}

}
