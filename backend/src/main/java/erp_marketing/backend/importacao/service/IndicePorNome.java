package erp_marketing.backend.importacao.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Encontra registros (lojas, produtos, plataformas) pelo nome escrito no CSV, sem diferenciar maiúsculas e acentos.
 * Como o nome não é único no banco, avisa quando há mais de um registro com o mesmo nome.
 */
public final class IndicePorNome<T> {

	private final Map<String, List<T>> porNome = new HashMap<>();

	public IndicePorNome(Collection<T> registros, Function<T, String> nome) {
		for (T registro : registros) {
			porNome.computeIfAbsent(ConversorCampos.normalizar(nome.apply(registro)), k -> new ArrayList<>())
					.add(registro);
		}
	}

	/**
	 * Lê o nome na coluna e devolve o único registro com esse nome. Se a coluna estiver vazia, o nome não existir
	 * ou houver mais de um registro com ele, registra o erro na linha e devolve null.
	 *
	 * @param descricao como o registro é chamado na mensagem, ex.: "loja", "produto"
	 */
	public T buscar(CamposDaLinha campos, String coluna, String descricao) {
		String nome = campos.texto(coluna, true, 255);
		if (nome == null) {
			return null;
		}
		List<T> encontrados = porNome.getOrDefault(ConversorCampos.normalizar(nome), List.of());
		if (encontrados.isEmpty()) {
			campos.erro(coluna, "Não existe " + descricao + " com o nome \"" + nome + "\".");
			return null;
		}
		if (encontrados.size() > 1) {
			campos.erro(coluna, "Há " + encontrados.size() + " registros de " + descricao + " com o nome \"" + nome
					+ "\". Renomeie-os no sistema para que o nome identifique um só.");
			return null;
		}
		return encontrados.get(0);
	}

}
