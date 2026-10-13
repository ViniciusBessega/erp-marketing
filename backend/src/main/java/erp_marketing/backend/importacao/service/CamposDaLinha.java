package erp_marketing.backend.importacao.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.function.Function;

import erp_marketing.backend.importacao.service.ConversorCampos.CampoInvalidoException;

/**
 * Lê os campos de uma linha já convertidos. Se o valor faltar (sendo obrigatório) ou for inválido,
 * registra o erro da linha e devolve null, para a validação continuar e mostrar todos os erros de uma vez.
 */
public final class CamposDaLinha {

	private final LinhaCsv linha;
	private final ErrosImportacao erros;

	public CamposDaLinha(LinhaCsv linha, ErrosImportacao erros) {
		this.linha = linha;
		this.erros = erros;
	}

	public int numero() {
		return linha.numero();
	}

	public void erro(String coluna, String mensagem) {
		erros.adicionar(linha.numero(), coluna, mensagem);
	}

	/** Esta linha já tem algum erro registrado? */
	public boolean temErro() {
		return erros.temErro(linha.numero());
	}

	public String texto(String coluna, boolean obrigatorio, int tamanhoMaximo) {
		String valor = linha.valor(coluna);
		if (valor == null) {
			if (obrigatorio) {
				erro(coluna, "Preencha a coluna \"" + coluna + "\".");
			}
			return null;
		}
		if (valor.length() > tamanhoMaximo) {
			erro(coluna, "Use no máximo " + tamanhoMaximo + " caracteres.");
			return null;
		}
		return valor;
	}

	public BigDecimal decimal(String coluna, boolean obrigatorio) {
		return converter(coluna, obrigatorio, ConversorCampos::decimal);
	}

	public Integer inteiro(String coluna, boolean obrigatorio) {
		return converter(coluna, obrigatorio, ConversorCampos::inteiro);
	}

	public LocalDate data(String coluna, boolean obrigatorio) {
		return converter(coluna, obrigatorio, ConversorCampos::data);
	}

	public LocalDateTime dataHora(String coluna, boolean obrigatorio) {
		return converter(coluna, obrigatorio, ConversorCampos::dataHora);
	}

	public <E extends Enum<E>> E opcao(String coluna, boolean obrigatorio, Class<E> tipo, Map<String, E> apelidos) {
		return converter(coluna, obrigatorio, texto -> ConversorCampos.opcao(texto, tipo, apelidos));
	}

	private <T> T converter(String coluna, boolean obrigatorio, Function<String, T> conversao) {
		String valor = texto(coluna, obrigatorio, Integer.MAX_VALUE);
		if (valor == null) {
			return null;
		}
		try {
			return conversao.apply(valor);
		} catch (CampoInvalidoException e) {
			erro(coluna, e.getMessage());
			return null;
		}
	}

}
