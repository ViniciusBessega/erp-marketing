package erp_marketing.backend.importacao.service;

import java.util.Map;

/**
 * Uma linha de dados do CSV.
 *
 * @param numero  número da linha no arquivo (o cabeçalho é a linha 1)
 * @param valores valor de cada coluna, já sem espaços nas pontas; célula vazia vira null
 */
public record LinhaCsv(int numero, Map<String, String> valores) {

	public String valor(String coluna) {
		return valores.get(coluna);
	}

}
