package erp_marketing.backend.importacao.service;

import java.util.List;

import erp_marketing.backend.comum.erro.NegocioException;
import erp_marketing.backend.importacao.entity.Importacao;
import erp_marketing.backend.importacao.entity.TipoImportacao;

/**
 * Importador de um tipo de arquivo CSV (RF35). Existe uma implementação por tipo (clientes, produtos...),
 * e o {@link ImportacaoService} escolhe a certa pelo {@link #tipo()}.
 *
 * @param <T> a linha (ou o grupo de linhas, nas vendas) já convertida e pronta para gravar
 */
public interface ImportadorCsv<T> {

	TipoImportacao tipo();

	/** Colunas aceitas, na ordem em que aparecem no arquivo modelo. */
	List<String> colunas();

	/** Colunas que precisam estar no cabeçalho. */
	List<String> obrigatorias();

	/** Valores de exemplo do arquivo modelo, na mesma ordem de {@link #colunas()}. */
	List<String> exemplo();

	/**
	 * Confere cada linha contra o banco e contra as outras linhas do arquivo, sem gravar nada.
	 * Os problemas vão para {@code erros}; o que estiver certo volta convertido.
	 */
	List<T> validar(List<LinhaCsv> linhas, ErrosImportacao erros);

	/** Grava os registros já validados, na transação da confirmação. */
	void gravar(List<T> registros, Importacao importacao);

	/**
	 * Executa a gravação de uma linha. Se um serviço recusar (ex.: alguém cadastrou o mesmo CPF entre a validação
	 * e a confirmação), a mensagem ganha o número da linha e a exceção desfaz a importação inteira.
	 */
	static void naLinha(int linha, Runnable gravacao) {
		try {
			gravacao.run();
		} catch (NegocioException e) {
			throw new NegocioException("Linha " + linha + ": " + e.getMessage());
		}
	}

}
